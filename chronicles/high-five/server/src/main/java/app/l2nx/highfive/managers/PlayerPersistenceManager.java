/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.character.LobbyQueries;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.identity.CharacterRowHolder;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.item.ItemRepository;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@SingleWriter
public class PlayerPersistenceManager {
    private static PlayerPersistenceManager instance;

    private final CharacterRepository characterRepository;
    private final CharacterSkillSaveRepository skillSaveRepository;
    private final Reentries reentries;
    private final ItemRepository itemRepository;
    private final WorldMail worldMail;
    private final IdManager idManager;
    private final TransactionTemplate transactionTemplate;
    private final BackgroundQueries queries;
    private final CharInfoTable characterInfo;
    private final List<CharacterRowHolder> rowHolders;
    private final IntSet deleting = new IntOpenHashSet();

    public PlayerPersistenceManager(
            CharacterRepository characterRepository,
            CharacterSkillSaveRepository skillSaveRepository,
            Reentries reentries,
            ItemRepository itemRepository,
            WorldMail worldMail,
            IdManager idManager,
            TransactionTemplate transactionTemplate,
            BackgroundQueries queries,
            CharInfoTable characterInfo,
            List<CharacterRowHolder> rowHolders) {
        this.characterRepository = characterRepository;
        this.skillSaveRepository = skillSaveRepository;
        this.reentries = reentries;
        this.itemRepository = itemRepository;
        this.worldMail = worldMail;
        this.idManager = idManager;
        this.transactionTemplate = transactionTemplate;
        this.queries = queries;
        this.characterInfo = characterInfo;
        this.rowHolders = List.copyOf(rowHolders);
        instance = this;
    }

    /**
     * Must run before any character is loaded.
     */
    @StartupPass
    public void cleanUpAtStart(Instant now) {
        WorldPartition.assertOwner();
        characterRepository.resetOnlineStatus();
        skillSaveRepository.deleteExpiredReuse(now);
        reentries.deleteEnded(now);
    }

    /**
     * A failure after the transaction began may hide a commit: the insert is then repeated until the database answers.
     * The character counts as being written until {@code inserted} has returned, so a selection of it waits.
     *
     * @param maxPerAccount {@code 0} for no limit
     * @param inserted on the world loop: empty when inserted, else why not
     */
    public void insertCharacter(
            GameClient client,
            LobbyQueries lobby,
            CharacterEntity character,
            int maxPerAccount,
            Consumer<Optional<CreateFailure>> inserted) {
        WorldPartition.assertOwner();
        WorldPartition.inFlightAggregates().tryBegin(character.id());
        lobby.run(
                client,
                () -> insertWithinLimit(character, maxPerAccount),
                refusal -> tell(character, refusal, inserted),
                failure -> {
                    if (failure instanceof CannotCreateTransactionException) {
                        log.error("Character {} not inserted", character.name(), failure);
                        tell(character, Optional.of(CreateFailure.CREATION_FAILED), inserted);
                        return;
                    }
                    log.warn("Character {} is inserted again: it may be stored already", character.name(), failure);
                    lobby.await(client);
                    queries.runUntilCommitted(
                            "Insert of character " + character.id(),
                            () -> insertAgain(character, maxPerAccount),
                            WorldPartition::offer,
                            refusal -> tell(character, refusal, inserted),
                            givenUp -> tell(character, Optional.of(CreateFailure.CREATION_FAILED), inserted));
                });
    }

    private void tell(
            CharacterEntity character, Optional<CreateFailure> refusal, Consumer<Optional<CreateFailure>> inserted) {
        try {
            if (refusal.isEmpty()) {
                characterInfo.add(CharacterAccess.builder()
                        .objectId(idManager.handleOf(character.id()))
                        .name(character.name())
                        .accessLevel(character.accessLevel())
                        .build());
            }
            inserted.accept(refusal);
        } finally {
            WorldPartition.inFlightAggregates().end(character.id());
        }
    }

    // The row of an earlier attempt takes the name and a place of the account itself.
    private Optional<CreateFailure> insertAgain(CharacterEntity character, int maxPerAccount) {
        final Optional<CreateFailure> refusal = insertWithinLimit(character, maxPerAccount);
        if (refusal.isPresent()
                && !characterRepository.findSummaries(List.of(character.id())).isEmpty()) {
            return Optional.empty();
        }
        return refusal;
    }

    private Optional<CreateFailure> insertWithinLimit(CharacterEntity character, int maxPerAccount) {
        try {
            return transactionTemplate.execute(status -> {
                if ((maxPerAccount != 0)
                        && (characterRepository.countByAccount(character.accountId()) >= maxPerAccount)) {
                    return Optional.of(CreateFailure.TOO_MANY_CHARACTERS);
                }
                characterRepository.insert(character);
                return Optional.empty();
            });
        } catch (DuplicateKeyException e) {
            return Optional.of(CreateFailure.NAME_ALREADY_EXISTS);
        }
    }

    /**
     * Applies the change in memory once the character is settled in the world, else to its rows off the loop as a write
     * of that character, so a selection waits for it. A character never stored has no rows: nothing is written.
     *
     * @param absent takes the character's id on the task executor and reads nothing of the world; tried again until it
     *     commits, holding the character meanwhile, so it must be idempotent; a constraint refusal releases it
     */
    public void applyToCharacter(int handle, Consumer<Player> inWorld, Consumer<UUID> absent) {
        WorldPartition.assertOwner();
        OfflineRows.whenSettled(handle, () -> {
            final Player player = World.getPlayer(handle);
            if (player != null) {
                inWorld.accept(player);
                return;
            }
            idManager.findId(handle).ifPresent(characterId -> {
                final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
                if (!inFlight.tryBegin(characterId)) {
                    inFlight.whenIdle(characterId, () -> applyToCharacter(handle, inWorld, absent));
                    return;
                }
                queries.runUntilCommitted(
                        "Rows of offline character " + characterId,
                        () -> {
                            absent.accept(characterId);
                            return characterId;
                        },
                        WorldPartition::offer,
                        inFlight::end,
                        refusal -> inFlight.end(characterId));
            });
        });
    }

    /**
     * Writes the deletion time off the loop, after any write of the character under way and once it has left memory.
     *
     * @param deleteAt when the character is deleted, {@code null} to cancel a pending deletion
     * @param written on the world loop: whether the time was written
     */
    public void updateDeleteTime(int objectId, Instant deleteAt, Consumer<Boolean> written) {
        WorldPartition.assertOwner();
        final Runnable write = () -> writeDeleteTime(objectId, deleteAt, written);
        // Written at once, the time is lost: a retried insert may have no row yet, a created character's first save
        // overwrites it. Not refused: the client shows no refused restore, and the deletion countdown would go on.
        idManager
                .findId(objectId)
                .ifPresentOrElse(
                        characterId -> WorldPartition.inFlightAggregates()
                                .whenIdle(
                                        characterId,
                                        () -> WorldPartition.loadedCharacters().whenReleased(characterId, write)),
                        write);
    }

    private void writeDeleteTime(int objectId, Instant deleteAt, Consumer<Boolean> written) {
        queries.run(
                () -> {
                    characterRepository.updateDeleteTime(objectId, deleteAt);
                    return true;
                },
                WorldPartition::offer,
                written,
                failure -> {
                    log.error("Deletion time of character {} not written", objectId, failure);
                    written.accept(false);
                });
    }

    /**
     * Rows are removed only after the mail settlement committed, so a refused one keeps the character for retry. A
     * deletion already under way answers its first caller only.
     *
     * @param deleted on the world loop: whether the character is gone
     */
    public void deleteCharacter(int objectId, Consumer<Boolean> deleted) {
        WorldPartition.assertOwner();
        final Optional<UUID> characterId = idManager.findId(objectId);
        if (characterId.isEmpty()) {
            log.warn("Character {} not deleted: it was never stored", objectId);
            deleted.accept(false);
            return;
        }
        // An insert that is made again would bring the deleted character back.
        if (WorldPartition.inFlightAggregates().isInFlight(characterId.get())) {
            log.warn("Character {} kept for the next deletion attempt: its rows are being written", objectId);
            deleted.accept(false);
            return;
        }
        if (!deleting.add(objectId)) {
            return;
        }
        worldMail.onCharacterDeleted(characterId.get(), settled -> {
            if (!settled) {
                deleting.remove(objectId);
                log.warn("Character {} kept for the next deletion attempt: its mail is not settled", objectId);
                deleted.accept(false);
                return;
            }
            queries.run(
                    () -> deleteRows(objectId),
                    WorldPartition::offer,
                    itemHandles -> {
                        deleting.remove(objectId);
                        forgetEverywhere(objectId, characterId.get());
                        itemHandles.forEach(idManager::releaseId);
                        idManager.releaseId(objectId);
                        deleted.accept(true);
                    },
                    failure -> {
                        deleting.remove(objectId);
                        log.error("Error deleting character {}.", objectId, failure);
                        deleted.accept(false);
                    });
        });
    }

    // A loaded holder's save would write rows naming the deleted character, whose released handle may name another.
    private void forgetEverywhere(int handle, UUID deletedId) {
        for (Aggregate aggregate : WorldPartition.writeBehind().aggregates()) {
            if (aggregate instanceof CharacterAggregate character) {
                character.player().forgetCharacter(handle, deletedId);
            }
        }
        rowHolders.forEach(holder -> holder.forgetCharacter(handle, deletedId));
    }

    private List<Integer> deleteRows(int objectId) {
        return transactionTemplate.execute(status -> {
            final List<Integer> deletedItems = itemRepository.deleteByOwner(objectId);
            characterRepository.delete(objectId);
            return deletedItems;
        });
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static PlayerPersistenceManager getInstance() {
        WorldPartition.assertOwner();
        final PlayerPersistenceManager current = instance;
        if (current == null) {
            throw new IllegalStateException("PlayerPersistenceManager is used before the Spring context created it.");
        }
        return current;
    }
}
