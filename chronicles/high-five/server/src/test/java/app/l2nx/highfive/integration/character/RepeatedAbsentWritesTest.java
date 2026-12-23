/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.AdminCharacterManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A write of an absent character is tried again until it commits, also after a commit whose answer was lost: the
 * writes whose idempotency more than one statement makes, written twice, leave the state of one write.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RepeatedAbsentWritesTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int CURSED_WEAPON = 8190;

    private final TransactionTemplate transactions =
            new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE));
    private final CharacterRepository characterRows = new CharacterRepository(JDBC, registry, DATA.template());
    private final ItemRepository itemRows = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            DATA.template(),
            new PetRepository(JDBC, registry));
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
    private final UUID characterId = insertCharacter();
    private final int handle = registry.handleOf(characterId);

    private Consumer<UUID> absentWrite() {
        final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.captor();
        verify(persistence).applyToCharacter(anyInt(), any(), absent.capture());
        return absent.getValue();
    }

    private Map<String, Object> row(String sql) {
        return JDBC.sql(sql).param(characterId).query().singleRow();
    }

    @Nested
    class RemoveCursedWeapon {
        @Test
        void removeFromOfflinePlayer_shouldLeaveTheStateOfOneWrite_whenWrittenTwice() {
            JDBC.sql("UPDATE characters SET karma = 9000, pk_kills = 40 WHERE id = ?")
                    .param(characterId)
                    .update();
            JDBC.sql("""
                INSERT INTO cursed_weapons (
                    item_template_id, character_id, holder_karma, holder_pk_kills, kill_count, ends_at)
                VALUES (?, ?, 10, 2, 5, ?)
                ON CONFLICT (item_template_id) DO UPDATE SET character_id = EXCLUDED.character_id\
                """).params(CURSED_WEAPON, characterId, JdbcTimes.utc(NOW)).update();
            insertItem(characterId, CURSED_WEAPON, 1);
            final CursedWeaponsManager manager = new CursedWeaponsManager(
                    DATA.repository(CursedWeaponRepository.class),
                    characterRows,
                    itemRows,
                    mock(ItemManager.class),
                    transactions,
                    mock(JdbcAggregateOperations.class),
                    mock(BackgroundQueries.class));
            final CursedWeapon weapon = mock(CursedWeapon.class);
            when(weapon.getItemId()).thenReturn(CURSED_WEAPON);
            when(weapon.getPlayerKarma()).thenReturn(10);
            when(weapon.getPlayerPkKills()).thenReturn(2);
            try (MockedStatic<PlayerPersistenceManager> bridge = mockStatic(PlayerPersistenceManager.class)) {
                bridge.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
                WorldLoopExtension.runInPass(() -> manager.removeFromOfflinePlayer(weapon, handle));
            }
            final Consumer<UUID> absent = absentWrite();

            absent.accept(characterId);
            absent.accept(characterId);

            assertThat(row("SELECT karma, pk_kills FROM characters WHERE id = ?"))
                    .containsEntry("karma", 10)
                    .containsEntry("pk_kills", 2);
            assertThat(row("SELECT count(*) AS weapons FROM items WHERE owner_id = ? AND item_template_id = 8190"))
                    .containsEntry("weapons", 0L);
            assertThat(JDBC.sql("SELECT count(*) FROM cursed_weapons WHERE item_template_id = ?")
                            .param(CURSED_WEAPON)
                            .query(Long.class)
                            .single())
                    .isZero();
        }
    }

    @Nested
    class RepairCharacter {
        @Test
        void repairCharacter_shouldLeaveTheStateOfOneWrite_whenWrittenTwice() {
            final UUID equipped = insertItem(characterId, 57, 1);
            JDBC.sql("UPDATE items SET location = 'PAPERDOLL' WHERE id = ?")
                    .param(equipped)
                    .update();
            JDBC.sql("""
                INSERT INTO character_shortcuts (character_id, class_index, page, slot, shortcut_type, target_id)
                VALUES (?, 0, 0, 0, 'ACTION', 2)\
                """).param(characterId).update();
            final String name = JDBC.sql("SELECT name FROM characters WHERE id = ?")
                    .param(characterId)
                    .query(String.class)
                    .single();
            final CharInfoTable characterInfo = new CharInfoTable(characterRows);
            final AdminCharacterManager admin = new AdminCharacterManager(
                    characterRows,
                    DATA.repository(CharacterShortcutRepository.class),
                    itemRows,
                    transactions,
                    characterInfo,
                    persistence);
            WorldLoopExtension.runInPass(() -> {
                characterInfo.add(CharacterAccess.builder()
                        .objectId(handle)
                        .name(name)
                        .accessLevel(0)
                        .build());
                admin.repairCharacter(name, -84318, 244579, -3730, player -> {});
            });
            final Consumer<UUID> absent = absentWrite();

            absent.accept(characterId);
            final Map<String, Object> once = row("SELECT location, version FROM items WHERE owner_id = ?");
            absent.accept(characterId);

            assertThat(row("SELECT x, y, z FROM characters WHERE id = ?"))
                    .containsEntry("x", -84318)
                    .containsEntry("y", 244579)
                    .containsEntry("z", -3730);
            assertThat(row("SELECT count(*) AS shortcuts FROM character_shortcuts WHERE character_id = ?"))
                    .containsEntry("shortcuts", 0L);
            assertThat(row("SELECT location, version FROM items WHERE owner_id = ?"))
                    .isEqualTo(once)
                    .containsEntry("location", "INVENTORY");
        }
    }
}
