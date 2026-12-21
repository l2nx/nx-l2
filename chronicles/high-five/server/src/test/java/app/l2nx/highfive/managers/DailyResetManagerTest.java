/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.world.GlobalVariableRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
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
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

// The reset writes every offline character's rows, so tests reading those tables of their own characters wait.
@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("character_recommendations")
@ResourceLock("character_skill_saves")
class DailyResetManagerTest extends RepositoryTest {
    // The reset arms a periodic timer on the loop, so each test gets its own loop.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int WONDROUS_CUBIC = 2510;
    // From the extensions' wall start, 12:00 UTC, to the next 06:30.
    private static final Duration UNTIL_NEXT_RESET = Duration.ofHours(18).plusMinutes(30);

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe(new SimpleMeterRegistry());
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final IdManager ids = new IdManager(registry);
    private final DailyResetManager manager = new DailyResetManager(
            data.repository(CharacterSkillSaveRepository.class),
            data.repository(CharacterRecommendationRepository.class),
            queries,
            new PlayerPersistenceManager(
                    mock(CharacterRepository.class),
                    mock(CharacterSkillSaveRepository.class),
                    mock(CharacterInstanceTimeRepository.class),
                    mock(ItemRepository.class),
                    mock(WorldMail.class),
                    ids,
                    mock(IdentityRegistry.class),
                    mock(TransactionTemplate.class),
                    queries,
                    mock(CharInfoTable.class),
                    List.of()));

    private UUID characterId;

    @BeforeEach
    void storeCharacter() {
        new GlobalVariablesManager(mock(GlobalVariableRepository.class), mock(JdbcAggregateOperations.class));
        characterId = insertCharacter();
        registry.handleOf(characterId);
        JDBC.sql("""
            INSERT INTO character_skill_saves (
                character_id, class_index, skill_id, skill_level, restore_type, reuse_delay_ms, reuse_ends_at,
                buff_order)
            VALUES (?, 0, ?, 1, 'REUSE', 86400000, ?, 1)\
            """)
                .param(characterId)
                .param(WONDROUS_CUBIC)
                .param(JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("""
            INSERT INTO character_recommendations (character_id, received, left_to_give, bonus_time_left_ms)
            VALUES (?, 25, 0, 0)\
            """).param(characterId).update();
    }

    private boolean reuseStored() {
        return JDBC.sql("SELECT count(*) FROM character_skill_saves WHERE character_id = ? AND skill_id = ?")
                        .param(characterId)
                        .param(WONDROUS_CUBIC)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    private int received() {
        return JDBC.sql("SELECT received FROM character_recommendations WHERE character_id = ?")
                .param(characterId)
                .query(Integer.class)
                .single();
    }

    private boolean resetInFlight() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.inFlightAggregates().isInFlight(DailyResetManager.OFFLINE_RESET_ID));
    }

    private void loadAfterTodaysReset() {
        WorldLoopExtension.runInPass(() -> {
            GlobalVariablesManager.getInstance().set(GlobalVariablesManager.DAILY_TASK_RESET, ClockBridge.wallMillis());
            manager.load();
        });
    }

    private static void passToTheNextReset() {
        WorldLoopExtension.passAfter(UNTIL_NEXT_RESET);
    }

    @Nested
    class AtStartup {
        @Test
        void load_shouldResetTheRowsOfOfflineCharactersInTheStartupPass_whenTheResetIsDue() {
            WorldLoopExtension.runInPass(manager::load);

            assertThat(reuseStored()).as("reuse once the startup pass ended").isFalse();
            assertThat(received()).as("received once the startup pass ended").isEqualTo(5);
            assertThat(executor).isEmpty();
            assertThat(resetInFlight()).isFalse();
        }
    }

    @Nested
    class Scheduled {
        @Test
        void load_shouldResetTheRowsOfOfflineCharactersOffTheLoop_atTheNextReset() {
            loadAfterTodaysReset();

            passToTheNextReset();
            assertThat(reuseStored()).as("reuse before the background write").isTrue();
            assertThat(received()).as("received before the background write").isEqualTo(25);
            WorldLoopExtension.settle(executor);

            assertThat(reuseStored()).isFalse();
            assertThat(received()).isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldHoldTheResetMark_untilTheBulkWritesEnded() {
            loadAfterTodaysReset();

            passToTheNextReset();
            assertThat(resetInFlight()).as("mark while the bulk writes run").isTrue();
            WorldLoopExtension.settle(executor);

            assertThat(resetInFlight()).isFalse();
        }

        @Test
        void load_shouldResetALoadingCharacterOffTheLoop_onceItsLoadEndedOutsideTheWorld() {
            loadAfterTodaysReset();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(characterId));

            passToTheNextReset();
            WorldLoopExtension.settle(executor);
            assertThat(reuseStored())
                    .as("reuse of the loading character after the bulk write")
                    .isTrue();
            assertThat(received())
                    .as("received of the loading character after the bulk write")
                    .isEqualTo(25);
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(characterId));
            WorldLoopExtension.settle(executor);

            assertThat(reuseStored()).isFalse();
            assertThat(received()).isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldResetACharacterMemoryHoldsInMemoryOnly_atTheNextReset() {
            final Player player = mock(Player.class);
            when(player.getRecomHave()).thenReturn(25);
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(player)
                            .parts(List.of())
                            .build()));
            loadAfterTodaysReset();

            passToTheNextReset();
            WorldLoopExtension.settle(executor);

            assertThat(reuseStored()).as("reuse row of the held character").isTrue();
            assertThat(received()).as("received row of the held character").isEqualTo(25);
            verify(player).setRecomLeft(20);
            verify(player).setRecomHave(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }
}
