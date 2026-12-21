/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.AdminCharacterManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminCharacterWritesTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SHORTCUT_ACTION = 2;

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe(new SimpleMeterRegistry());
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final JdbcClient jdbc = JdbcClient.create(dataSource);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final TransactionTemplate transactions =
            new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final CharacterRepository characterRows = new CharacterRepository(jdbc, registry, data.template());
    private final ItemRepository itemRows =
            new ItemRepository(jdbc, registry, data.template(), new PetRepository(jdbc, registry));
    private final CharInfoTable characterInfo = new CharInfoTable(characterRows);
    private AdminCharacterManager admin;
    private CharacterAccessTable access;

    @BeforeEach
    void setUp() {
        final PlayerPersistenceManager persistence = new PlayerPersistenceManager(
                characterRows,
                data.repository(CharacterSkillSaveRepository.class),
                data.repository(CharacterInstanceTimeRepository.class),
                itemRows,
                mock(WorldMail.class),
                new IdManager(registry),
                registry,
                transactions,
                queries,
                characterInfo,
                List.of());
        admin = new AdminCharacterManager(
                characterRows,
                data.repository(CharacterShortcutRepository.class),
                itemRows,
                transactions,
                characterInfo,
                persistence);
        access = new CharacterAccessTable(characterRows, characterInfo, persistence);
    }

    @Nested
    class MoveCharacter {
        @Test
        void moveCharacter_shouldWriteThePositionOffTheLoop_whenTheCharacterIsAbsent() {
            final UUID id = knownCharacter();

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> admin.moveCharacter(name(id), 10, 20, 30, player -> {}));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(JDBC.sql("SELECT x, y, z FROM characters WHERE id = ?")
                            .param(id)
                            .query((rs, rowNum) -> List.of(rs.getInt("x"), rs.getInt("y"), rs.getInt("z")))
                            .single())
                    .containsExactly(10, 20, 30);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void moveCharacter_shouldWriteNothing_whenNoCharacterHasTheName() {
            final boolean actual =
                    WorldLoopExtension.callInPass(() -> admin.moveCharacter("nobody", 10, 20, 30, player -> {}));

            assertThat(actual).isFalse();
            assertThat(executor).isEmpty();
        }
    }

    @Nested
    class ClearClanPenalty {
        @Test
        void clearClanJoinPenalty_shouldClearOnlyTheJoinPenaltyOffTheLoop_whenTheCharacterIsAbsent() {
            final UUID id = knownCharacter();
            penalize(id);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> admin.clearClanJoinPenalty(name(id), player -> {}));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(penalties(id)).containsEntry("join", null).containsEntry("create", NOW);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void clearClanCreatePenalty_shouldClearOnlyTheCreatePenaltyOffTheLoop_whenTheCharacterIsAbsent() {
            final UUID id = knownCharacter();
            penalize(id);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> admin.clearClanCreatePenalty(name(id), player -> {}));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(penalties(id)).containsEntry("join", NOW).containsEntry("create", null);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    @Nested
    class RepairCharacter {
        @Test
        void repairCharacter_shouldMoveDropTheShortcutsAndUnequipOffTheLoop_whenTheCharacterIsAbsent() {
            final UUID id = knownCharacter();
            final UUID itemId = insertItem(id, 57, 1);
            JDBC.sql("UPDATE items SET location = 'PAPERDOLL' WHERE id = ?")
                    .param(itemId)
                    .update();
            JDBC.sql("""
                INSERT INTO character_shortcuts (character_id, class_index, page, slot, shortcut_type, target_id)
                VALUES (?, 0, 0, 0, 'ACTION', ?)\
                """).param(id).param(SHORTCUT_ACTION).update();

            final boolean actual = WorldLoopExtension.callInPass(
                    () -> admin.repairCharacter(name(id), -84318, 244579, -3730, player -> {}));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(JDBC.sql("SELECT x FROM characters WHERE id = ?")
                            .param(id)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(-84318);
            assertThat(JDBC.sql("SELECT count(*) FROM character_shortcuts WHERE character_id = ?")
                            .param(id)
                            .query(Integer.class)
                            .single())
                    .isZero();
            assertThat(JDBC.sql("SELECT location FROM items WHERE id = ?")
                            .param(itemId)
                            .query(String.class)
                            .single())
                    .isEqualTo("INVENTORY");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void repairCharacter_shouldWriteNothing_whenNoCharacterHasTheName() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> admin.repairCharacter("nobody", -84318, 244579, -3730, player -> {}));

            assertThat(actual).isFalse();
            assertThat(executor).isEmpty();
        }
    }

    @Nested
    class SetAccessLevel {
        @Test
        void setAccessLevel_shouldWriteTheLevelOffTheLoopAndKeepItKnown_whenTheCharacterIsAbsent() {
            final UUID id = knownCharacter();
            final int handle = registry.handleOf(id);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> access.setAccessLevel(name(id), 5, player -> {}));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(JDBC.sql("SELECT access_level FROM characters WHERE id = ?")
                            .param(id)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(5);
            assertThat(WorldLoopExtension.callInPass(() -> characterInfo.getAccessLevelById(handle)))
                    .isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void setAccessLevel_shouldWriteNothing_whenNoCharacterHasTheName() {
            final boolean actual =
                    WorldLoopExtension.callInPass(() -> access.setAccessLevel("nobody", 5, player -> {}));

            assertThat(actual).isFalse();
            assertThat(executor).isEmpty();
        }
    }

    private UUID knownCharacter() {
        final UUID id = insertCharacter();
        final CharacterAccess character = CharacterAccess.builder()
                .objectId(registry.handleOf(id))
                .name(name(id))
                .accessLevel(0)
                .build();
        WorldLoopExtension.runInPass(() -> characterInfo.add(character));
        return id;
    }

    private static String name(UUID id) {
        return JDBC.sql("SELECT name FROM characters WHERE id = ?")
                .param(id)
                .query(String.class)
                .single();
    }

    private static void penalize(UUID id) {
        JDBC.sql("UPDATE characters SET clan_join_penalty_ends_at = ?, clan_create_penalty_ends_at = ? WHERE id = ?")
                .param(JdbcTimes.utc(NOW))
                .param(JdbcTimes.utc(NOW))
                .param(id)
                .update();
    }

    private static Map<String, Object> penalties(UUID id) {
        return JDBC.sql("""
            SELECT clan_join_penalty_ends_at, clan_create_penalty_ends_at FROM characters WHERE id = ?\
            """)
                .param(id)
                .query((rs, rowNum) -> {
                    final Map<String, Object> ends = new HashMap<>();
                    ends.put("join", JdbcTimes.instant(rs, "clan_join_penalty_ends_at"));
                    ends.put("create", JdbcTimes.instant(rs, "clan_create_penalty_ends_at"));
                    return ends;
                })
                .single();
    }
}
