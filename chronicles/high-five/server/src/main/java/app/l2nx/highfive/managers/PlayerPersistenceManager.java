/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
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
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@SingleWriter
public class PlayerPersistenceManager {
    private static PlayerPersistenceManager instance;

    private final CharacterRepository characterRepository;
    private final CharacterSkillSaveRepository skillSaveRepository;
    private final CharacterInstanceTimeRepository instanceTimeRepository;
    private final ItemRepository itemRepository;
    private final WorldMail worldMail;
    private final IdManager idManager;
    private final IdentityRegistry registry;
    private final TransactionTemplate transactionTemplate;
    private final BackgroundQueries queries;
    private final CharInfoTable characterInfo;
    private final List<CharacterRowHolder> rowHolders;
    // World loop only.
    private final IntSet deleting = new IntOpenHashSet();

    public PlayerPersistenceManager(
            CharacterRepository characterRepository,
            CharacterSkillSaveRepository skillSaveRepository,
            CharacterInstanceTimeRepository instanceTimeRepository,
            ItemRepository itemRepository,
            WorldMail worldMail,
            IdManager idManager,
            IdentityRegistry registry,
            TransactionTemplate transactionTemplate,
            BackgroundQueries queries,
            CharInfoTable characterInfo,
            List<CharacterRowHolder> rowHolders) {
        this.characterRepository = characterRepository;
        this.skillSaveRepository = skillSaveRepository;
        this.instanceTimeRepository = instanceTimeRepository;
        this.itemRepository = itemRepository;
        this.worldMail = worldMail;
        this.idManager = idManager;
        this.registry = registry;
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
        instanceTimeRepository.deleteExpired(now);
        itemRepository.deleteVoid();
    }

    public UUID characterIdOf(int objectId) {
        WorldPartition.assertOwner();
        return registry.idOf(objectId);
    }

    /**
     * The account limit is checked in the insert's transaction; the name's unique key refuses a name another account
     * took meanwhile.
     *
     * @param maxPerAccount {@code 0} for no limit
     * @param inserted on the world loop: empty when inserted, else why not
     */
    public void insertCharacter(
            CharacterEntity character, int maxPerAccount, Consumer<Optional<CreateFailure>> inserted) {
        WorldPartition.assertOwner();
        queries.run(
                () -> insertWithinLimit(character, maxPerAccount),
                WorldPartition::offer,
                refusal -> {
                    if (refusal.isEmpty()) {
                        characterInfo.add(CharacterAccess.builder()
                                .objectId(registry.handleOf(character.id()))
                                .name(character.name())
                                .accessLevel(character.accessLevel())
                                .build());
                    }
                    inserted.accept(refusal);
                },
                failure -> {
                    log.error("Character {} not inserted", character.name(), failure);
                    inserted.accept(Optional.of(CreateFailure.CREATION_FAILED));
                });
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
     * Writes the mark off the loop as a write of the character: it starts after the write in flight and holds the
     * character until it committed, so neither a later mark nor the next load's online mark commits before it.
     */
    public void markOnlineStatus(UUID characterId, OnlineStatus status, Instant lastAccess) {
        WorldPartition.assertOwner();
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(characterId, () -> {
            inFlight.tryBegin(characterId);
            queries.run(
                    () -> {
                        characterRepository.updateOnlineStatus(characterId, status, lastAccess);
                        return characterId;
                    },
                    WorldPartition::offer,
                    inFlight::end,
                    failure -> {
                        log.error("Online status {} of character {} not written", status, characterId, failure);
                        inFlight.end(characterId);
                    });
        });
    }

    /**
     * Applies a change to a character: in memory once it is settled in the world, else to its rows off the loop as a
     * write of that character, so a selection waits for the write instead of reading the rows it is about to change
     * (persistence §4.7). A character never stored has no rows: nothing is written.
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
     * Writes off the loop the time of a character that is not loaded.
     *
     * @param deleteAt when the character is deleted, {@code null} to cancel a pending deletion
     * @param written on the world loop: whether the time was written
     */
    public void updateDeleteTime(int objectId, Instant deleteAt, Consumer<Boolean> written) {
        WorldPartition.assertOwner();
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

    // Their saves would write rows naming a character that is gone, and a released handle may name another later.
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
