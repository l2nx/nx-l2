/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.StoredCharacterRepository;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.DailyResetManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import java.sql.SQLException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** The online mark commits with the read, before the player exists, so the logout save never commits before it. */
@Slf4j
@Component
public class CharacterLoader {
    static final int READ_RETRIES = 3;
    private static final String SERIALIZATION_FAILURE = "40001";

    private final StoredCharacterRepository rows;
    private final CharacterParts parts;
    private final IdentityRegistry registry;
    private final CharInfoTable characters;
    private final BackgroundQueries queries;
    private final TransactionTemplate transactions;
    private final Clock wallClock;

    public CharacterLoader(
            StoredCharacterRepository rows,
            CharacterParts parts,
            IdentityRegistry registry,
            CharInfoTable characters,
            BackgroundQueries queries,
            PlatformTransactionManager transactionManager,
            GameClock clock) {
        this.rows = rows;
        this.parts = parts;
        this.registry = registry;
        this.characters = characters;
        this.queries = queries;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.wallClock = clock.wallClock();
    }

    /** The caller holds the session; every path here releases it. */
    public void load(UUID characterId, GameClient client, Consumer<Player> onBuilt) {
        if (!WorldPartition.loadedCharacters().startLoading(characterId)) {
            throw new IllegalStateException("Character " + characterId + " is loading already");
        }
        final UUID accountId = client.getAccountId();
        WorldPartition.loadedGameAccounts().pin(accountId);
        try {
            // Rows of the account written off the loop (transmog unlocks) hold its mark, as does the offline daily
            // reset: the read starts after them.
            final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
            inFlight.whenIdle(
                    accountId,
                    () -> inFlight.whenIdle(
                            characterId,
                            () -> inFlight.whenIdle(
                                    DailyResetManager.OFFLINE_RESET_ID,
                                    () -> queries.run(
                                            () -> readAndMarkOnline(characterId),
                                            WorldPartition::offer,
                                            stored -> built(characterId, accountId, client, stored, onBuilt),
                                            failure -> failed(characterId, accountId, client, failure)))));
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            loadEnded(characterId, accountId);
            throw e;
        }
    }

    private void built(
            UUID characterId, UUID accountId, GameClient client, StoredCharacter stored, Consumer<Player> onBuilt) {
        if (client.getConnectionState() != SessionState.AUTHED) {
            client.session().release();
            discard(characterId, accountId);
            return;
        }
        final Player player;
        try {
            player = build(stored);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Character {} could not be built from its rows", characterId, e);
            client.port().emitAndClose(ServerClosed.INSTANCE);
            client.session().release();
            discard(characterId, accountId);
            return;
        }
        WorldPartition.loadedCharacters().loaded(characterId, player);
        try {
            onBuilt.accept(player);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Character {} was built but its selection failed", characterId, e);
            client.port().emitAndClose(ServerClosed.INSTANCE);
            Disconnection.of(client, player).storeAndDelete();
        } finally {
            client.session().release();
            loadEnded(characterId, accountId);
        }
    }

    /** The stored row is the one inserted; the character has no other rows yet. */
    public void registerCreated(Player created) {
        final StoredCharacter stored = StoredCharacter.builder()
                .characterId(created.getCharacterId())
                .character(created.characterRow())
                .subclasses(List.of())
                .petItems(List.of())
                .inventory(List.of())
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .ofSlices(SavedRows.NONE)
                .macros(List.of())
                .recipes(List.of())
                .recipeShop(List.of())
                .bookmarks(List.of())
                .premiumItems(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .variables(Map.of())
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .instanceTimes(Map.of())
                .offlinePlaySettings(List.of())
                .shortcuts(Map.of())
                .itemReuses(List.of())
                .offlineTradeItems(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .questStates(List.of())
                        .questVariables(List.of())
                        .transmogItemIds(List.of())
                        .build())
                .build();
        WorldPartition.writeBehind().register(parts.aggregate(stored, created));
        WorldPartition.loadedCharacters().loaded(created.getCharacterId(), created);
    }

    /**
     * Builds a character the server puts into the world itself, for the task that spawns it. It counts as loaded like a
     * selected one: a later selection waits for its last save, and a value transaction still finds it out of the world.
     */
    public Player restore(StoredCharacter stored) {
        final Player player = build(stored);
        WorldPartition.loadedCharacters().loaded(stored.characterId(), player);
        WorldPartition.loadedCharacters().entered(stored.characterId(), player);
        return player;
    }

    /** Builds the player and registers it for write-behind; its release unregisters it. */
    Player build(StoredCharacter stored) {
        final StoredCharacter current = withExistingRelations(stored);
        final Player player = Player.load(current);
        WorldPartition.writeBehind().register(parts.aggregate(current, player));
        return player;
    }

    // A read that began before a deletion committed still names the deleted character; the table no longer does.
    private StoredCharacter withExistingRelations(StoredCharacter stored) {
        final Map<UUID, String> contacts = new LinkedHashMap<>();
        stored.contacts().forEach((contactId, name) -> {
            if (exists(contactId)) {
                contacts.put(contactId, name);
            }
        });
        return stored.toBuilder()
                .friends(stored.friends().stream().filter(this::exists).toList())
                .blocked(stored.blocked().stream().filter(this::exists).toList())
                .contacts(contacts)
                .build();
    }

    private boolean exists(UUID characterId) {
        final OptionalInt handle = registry.findHandle(characterId);
        return handle.isPresent() && (characters.getNameById(handle.getAsInt()) != null);
    }

    private void failed(UUID characterId, UUID accountId, GameClient client, RuntimeException failure) {
        loadEnded(characterId, accountId);
        log.error("Character {} could not be loaded", characterId, failure);
        client.port().emitAndClose(ServerClosed.INSTANCE);
        client.session().release();
    }

    // The load ends only after the offline mark, so a waiting next load never has its online mark overtaken.
    private void discard(UUID characterId, UUID accountId) {
        queries.run(
                () -> {
                    markOffline(characterId);
                    return characterId;
                },
                WorldPartition::offer,
                done -> loadEnded(characterId, accountId),
                failure -> {
                    log.error(
                            "Character {} stays marked online: its discarded load was not marked offline",
                            characterId,
                            failure);
                    loadEnded(characterId, accountId);
                });
    }

    private static void loadEnded(UUID characterId, UUID accountId) {
        WorldPartition.loadedCharacters().loadEnded(characterId);
        WorldPartition.loadedGameAccounts().unpin(accountId);
    }

    public Optional<StoredCharacter> read(UUID characterId) {
        return transactions.execute(status -> rows.find(characterId));
    }

    StoredCharacter readAndMarkOnline(UUID characterId) {
        for (int retry = 0; ; retry++) {
            try {
                return readAndMarkOnlineOnce(characterId);
            } catch (RuntimeException e) {
                if ((retry == READ_RETRIES) || !serializationFailure(e)) {
                    throw e;
                }
                log.debug("Character {} read again after a serialization failure", characterId, e);
            }
        }
    }

    private StoredCharacter readAndMarkOnlineOnce(UUID characterId) {
        return transactions.execute(status -> {
            final StoredCharacter stored = rows.find(characterId)
                    .orElseThrow(() -> new IllegalStateException("Character " + characterId + " has no row"));
            rows.updateOnlineStatus(characterId, OnlineStatus.ONLINE, wallClock.instant());
            return stored;
        });
    }

    private static boolean serializationFailure(RuntimeException failure) {
        if (failure instanceof PessimisticLockingFailureException) {
            return true;
        }
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if ((cause instanceof SQLException sql) && SERIALIZATION_FAILURE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    void markOffline(UUID characterId) {
        transactions.executeWithoutResult(
                status -> rows.updateOnlineStatus(characterId, OnlineStatus.OFFLINE, wallClock.instant()));
    }
}
