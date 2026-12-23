/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.StoredCharacterRepository;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.managers.DailyResetManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
public class CharacterLoader {
    private final StoredCharacterRepository rows;
    private final CharacterParts parts;
    private final IdentityRegistry registry;
    private final CharInfoTable characters;
    private final BackgroundQueries queries;
    private final TransactionTemplate transactions;

    public CharacterLoader(
            StoredCharacterRepository rows,
            CharacterParts parts,
            IdentityRegistry registry,
            CharInfoTable characters,
            BackgroundQueries queries,
            PlatformTransactionManager transactionManager) {
        this.rows = rows;
        this.parts = parts;
        this.registry = registry;
        this.characters = characters;
        this.queries = queries;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.transactions.setReadOnly(true);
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
                                            () -> readStored(characterId),
                                            WorldPartition::offer,
                                            stored -> MassWork.run(
                                                    Kind.LOGIN,
                                                    () -> built(characterId, accountId, client, stored, onBuilt)),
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
            loadEnded(characterId, accountId);
            return;
        }
        final Player player;
        try {
            player = build(stored);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Character {} could not be built from its rows", characterId, e);
            client.port().emitAndClose(ServerClosed.INSTANCE);
            client.session().release();
            loadEnded(characterId, accountId);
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
                .premiumItems(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .variables(Map.of())
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlinePlaySettings(List.of())
                .shortcuts(Map.of())
                .itemReuses(List.of())
                .offlineTradeItems(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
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

    /**
     * Builds a character that does not exist, as a real one, and takes it apart again: it is not registered, never saved, and
     * nothing of it is left. For the warm-up of the login.
     *
     * @param sample with a name no real character can have, which would lose it here
     */
    public void rehearse(StoredCharacter sample, Consumer<Player> built) {
        try {
            final Player player = Player.load(sample);
            try {
                final CharacterAggregate aggregate = parts.aggregate(sample, player);
                built.accept(player);
                // What the first save asks.
                aggregate.parts().forEach(AggregatePart::changes);
            } finally {
                takeApart(player, sample.character().accountId());
            }
        } finally {
            forget(sample);
        }
    }

    // As a load that fails half way.
    private static void takeApart(Player player, UUID accountId) {
        player.stopAllTasks();
        player.getStatus().stopHpMpRegeneration();
        player.getInventory().discard();
        player.getWarehouse().discard();
        player.getFreight().discard();
        KeptPetItems.forget(player);
        WorldPartition.loadedGameAccounts().detach(player, accountId);
        Replication.forget(player);
    }

    // By its rows, however far it was built: nobody may find it by its name, nor its handles be kept.
    private void forget(StoredCharacter sample) {
        final IdManager handles = IdManager.getInstance();
        handles.findHandle(sample.characterId()).ifPresent(characters::removeName);
        Stream.concat(
                        Stream.of(sample.characterId()),
                        Stream.of(sample.inventory(), sample.warehouse(), sample.freight())
                                .flatMap(List::stream)
                                .map(ItemEntity::id))
                .forEach(id -> handles.findHandle(id).ifPresent(handles::releaseId));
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
        return stored.toBuilder()
                .friends(stored.friends().stream().filter(this::exists).toList())
                .blocked(stored.blocked().stream().filter(this::exists).toList())
                .contacts(existing(stored.contacts()))
                .otherCharacters(existing(stored.otherCharacters()))
                .build();
    }

    private Map<UUID, String> existing(Map<UUID, String> names) {
        final Map<UUID, String> existing = new LinkedHashMap<>(names);
        existing.keySet().removeIf(characterId -> !exists(characterId));
        return existing;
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

    private static void loadEnded(UUID characterId, UUID accountId) {
        WorldPartition.loadedCharacters().loadEnded(characterId);
        WorldPartition.loadedGameAccounts().unpin(accountId);
    }

    public Optional<StoredCharacter> read(UUID characterId) {
        return transactions.execute(status -> rows.find(characterId));
    }

    private StoredCharacter readStored(UUID characterId) {
        return read(characterId)
                .orElseThrow(() -> new IllegalStateException("Character " + characterId + " has no row"));
    }
}
