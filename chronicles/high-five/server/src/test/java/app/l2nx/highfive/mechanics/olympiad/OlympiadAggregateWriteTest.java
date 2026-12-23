/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleSnapshotRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadPassesRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadStatusRepository;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

/**
 * Every table of the olympiad: what memory holds after a change is what the database holds after a save. It sits in
 * the olympiad's package, since the period tasks that change the nobles are not reachable from outside.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OlympiadConfig")
class OlympiadAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID OLYMPIAD_ID = AggregateIds.named(OlympiadAggregate.TYPE);
    private static final Instant VALIDATION_END = WorldLoopExtension.WALL_START.plus(Duration.ofHours(1));

    private final OlympiadStatusRepository statusRows = DATA.repository(OlympiadStatusRepository.class);
    private final OlympiadNobleRepository nobleRows = DATA.repository(OlympiadNobleRepository.class);
    private final OlympiadNobleSnapshotRepository snapshotRows = DATA.repository(OlympiadNobleSnapshotRepository.class);
    private final OlympiadPassesRepository passesRows = DATA.repository(OlympiadPassesRepository.class);
    private final Olympiad olympiad = olympiad();
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private boolean olympiadEnabled;
    private long weekPeriod;
    private long competitionPeriod;
    private int startTime;
    private int noble;

    private Olympiad olympiad() {
        return new Olympiad(
                statusRows,
                nobleRows,
                snapshotRows,
                new OlympiadFightRepository(JDBC, registry),
                passesRows,
                new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
                DATA.template());
    }

    @BeforeEach
    void storeOlympiad() {
        olympiadEnabled = OlympiadConfig.OLYMPIAD_ENABLED;
        weekPeriod = OlympiadConfig.OLYMPIAD_WPERIOD;
        competitionPeriod = OlympiadConfig.OLYMPIAD_CPERIOD;
        startTime = OlympiadConfig.OLYMPIAD_START_TIME;
        OlympiadConfig.OLYMPIAD_ENABLED = true;
        new IdManager(registry);
        bind(AntiFeedManager.class, AntiFeedManager::getInstance, mock(AntiFeedManager.class));
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenAnswer(call -> "noble" + call.getArgument(0));
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM olympiad_passes").update();
        JDBC.sql("DELETE FROM olympiad_nobles_eom").update();
        JDBC.sql("DELETE FROM olympiad_nobles").update();
        JDBC.sql("DELETE FROM olympiad_status").update();
        JDBC.sql("""
            INSERT INTO olympiad_status (id, current_cycle, period, olympiad_ends_at, validation_ends_at)
            VALUES (0, 3, 'VALIDATION', '2026-01-01T00:00:00Z', ?)\
            """).param(VALIDATION_END.atOffset(ZoneOffset.UTC)).update();
        final UUID nobleId = insertCharacter();
        noble = registry.handleOf(nobleId);
        JDBC.sql("""
            INSERT INTO olympiad_nobles (
                character_id, class_id, olympiad_points, competitions_done, competitions_won, competitions_lost,
                competitions_drawn, competitions_done_week, competitions_done_week_classed,
                competitions_done_week_non_classed, competitions_done_week_team)
            VALUES (?, 88, 0, 12, 7, 4, 1, 0, 0, 0, 0)\
            """).param(nobleId).update();
        JDBC.sql("""
            INSERT INTO olympiad_nobles_eom (
                character_id, class_id, olympiad_points, competitions_done, competitions_won, competitions_lost,
                competitions_drawn)
            VALUES (?, 88, 40, 12, 7, 4, 1)\
            """).param(nobleId).update();
        WorldLoopExtension.runInPass(olympiad::load);
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        OlympiadConfig.OLYMPIAD_ENABLED = olympiadEnabled;
        OlympiadConfig.OLYMPIAD_WPERIOD = weekPeriod;
        OlympiadConfig.OLYMPIAD_CPERIOD = competitionPeriod;
        OlympiadConfig.OLYMPIAD_START_TIME = startTime;
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private StatSet newNoble() {
        final StatSet stats = new StatSet();
        stats.set(Olympiad.CLASS_ID, 93);
        stats.set(Olympiad.CHAR_NAME, "newcomer");
        stats.set(Olympiad.POINTS, 10);
        stats.set(Olympiad.COMP_DONE, 0);
        stats.set(Olympiad.COMP_WON, 0);
        stats.set(Olympiad.COMP_LOST, 0);
        stats.set(Olympiad.COMP_DRAWN, 0);
        stats.set(Olympiad.COMP_DONE_WEEK, 0);
        stats.set(Olympiad.COMP_DONE_WEEK_CLASSED, 0);
        stats.set(Olympiad.COMP_DONE_WEEK_NON_CLASSED, 0);
        stats.set(Olympiad.COMP_DONE_WEEK_TEAM, 0);
        return stats;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(OLYMPIAD_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class EndOfAPeriod {
        private final int minimum = OlympiadConfig.OLYMPIAD_MIN_MATCHES;
        private final int bestRank = OlympiadConfig.OLYMPIAD_RANK1_POINTS;
        private final int perPoint = OlympiadConfig.OLYMPIAD_GP_PER_POINT;
        private final int maxPoints = OlympiadConfig.OLYMPIAD_MAX_POINTS;
        private final long validation = OlympiadConfig.OLYMPIAD_VPERIOD;
        // Each is one transaction; a dying server has done some of them.
        private final Deque<Runnable> writes = new ArrayDeque<>();
        private Olympiad beforeTheEnd;

        @BeforeEach
        void competition() {
            OlympiadConfig.OLYMPIAD_WPERIOD = Duration.ofDays(7).toMillis();
            OlympiadConfig.OLYMPIAD_CPERIOD = Duration.ofHours(1).toMillis();
            OlympiadConfig.OLYMPIAD_START_TIME = 23;
            OlympiadConfig.OLYMPIAD_MIN_MATCHES = 5;
            OlympiadConfig.OLYMPIAD_RANK1_POINTS = 100;
            OlympiadConfig.OLYMPIAD_GP_PER_POINT = 1_000;
            OlympiadConfig.OLYMPIAD_MAX_POINTS = 10;
            OlympiadConfig.OLYMPIAD_VPERIOD = Duration.ofDays(1).toMillis();
            bind(Hero.class, Hero::getInstance, mock(Hero.class));
            JDBC.sql("""
                UPDATE olympiad_status
                SET period = 'COMPETITION', olympiad_ends_at = ?, next_weekly_change_at = ?, validation_ends_at = NULL\
                """)
                    .param(VALIDATION_END.atOffset(ZoneOffset.UTC))
                    .param(VALIDATION_END.atOffset(ZoneOffset.UTC))
                    .update();
            JDBC.sql("UPDATE olympiad_nobles SET olympiad_points = 50").update();
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    JDBC_TEMPLATE,
                    new DataSourceTransactionManager(DATA_SOURCE),
                    writes::add,
                    new SimpleMeterRegistry()));
            beforeTheEnd = olympiad();
            WorldLoopExtension.runInPass(beforeTheEnd::load);
        }

        @AfterEach
        void restorePoints() {
            OlympiadConfig.OLYMPIAD_MIN_MATCHES = minimum;
            OlympiadConfig.OLYMPIAD_RANK1_POINTS = bestRank;
            OlympiadConfig.OLYMPIAD_GP_PER_POINT = perPoint;
            OlympiadConfig.OLYMPIAD_MAX_POINTS = maxPoints;
            OlympiadConfig.OLYMPIAD_VPERIOD = validation;
        }

        private static List<String> stored() {
            return JDBC.sql("""
                SELECT period || ', points ' || (SELECT sum(olympiad_points) FROM olympiad_nobles)
                    || ', passes ' || (SELECT coalesce(sum(passes), 0) FROM olympiad_passes)
                FROM olympiad_status\
                """).query(String.class).list();
        }

        /** A server that dies at any moment has ended the period for everybody or for nobody. */
        @Test
        void run_shouldStoreTheEndWithThePassesOfIt_inOneCommit() {
            WorldLoopExtension.runInPass(() -> beforeTheEnd.new OlympiadEndTask(beforeTheEnd.heroesToBe).run());
            assertThat(stored()).as("before a write").containsExactly("COMPETITION, points 50, passes 0");

            writes.remove().run();

            assertThat(stored()).containsExactly("VALIDATION, points 0, passes 110000");
        }

        /** However many months it was off: one period ends, and the validation of it begins now. */
        @Test
        void load_shouldEndThePeriodAtOnce_whenItWasDueWhileTheServerWasOff() {
            JDBC.sql("UPDATE olympiad_status SET olympiad_ends_at = ?")
                    .param(WorldLoopExtension.WALL_START
                            .minus(Duration.ofDays(100))
                            .atOffset(ZoneOffset.UTC))
                    .update();

            WorldLoopExtension.runInPass(() -> olympiad().load());
            WorldLoopExtension.settle(writes);

            assertThat(stored()).containsExactly("VALIDATION, points 0, passes 110000");
            assertThat(statusRows.findAll()).singleElement().satisfies(status -> {
                assertThat(status.currentCycle()).isEqualTo(3);
                assertThat(status.validationEndsAt()).isAfter(WorldLoopExtension.WALL_START);
            });
        }

        @Test
        void run_shouldPayNobodyAgain_whenTheServerStartsInTheValidation() {
            WorldLoopExtension.runInPass(() -> beforeTheEnd.new OlympiadEndTask(beforeTheEnd.heroesToBe).run());
            WorldLoopExtension.settle(writes);

            WorldLoopExtension.runInPass(() -> olympiad().load());
            WorldLoopExtension.settle(writes);

            assertThat(stored()).containsExactly("VALIDATION, points 0, passes 110000");
        }
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteEveryTableAsMemoryHoldsIt(Consumer<OlympiadAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(OlympiadAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> {
                assertThat(statusRows.findAll()).containsExactlyElementsOf(olympiad.statusRows());
                assertThat(nobleRows.findAll()).containsExactlyInAnyOrderElementsOf(olympiad.nobleRows());
                assertThat(snapshotRows.findAll()).containsExactlyInAnyOrderElementsOf(olympiad.snapshotRows());
            });
        }

        static Stream<Named<Consumer<OlympiadAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("olympiad_status: update", t -> t.olympiad.currentCycle = 4),
                    Named.of(
                            "olympiad_nobles: insert",
                            t -> t.olympiad.addNobleStats(t.registry.handleOf(insertCharacter()), t.newNoble())),
                    Named.of(
                            "olympiad_nobles: update",
                            t -> t.olympiad.getNobleStats(t.noble).set(Olympiad.POINTS, 77)),
                    Named.of("olympiad_nobles: delete", t -> t.olympiad.deleteNobles()),
                    Named.of("olympiad_nobles_eom: replace", t -> {
                        t.olympiad.getNobleStats(t.noble).set(Olympiad.POINTS, 55);
                        t.olympiad.addNobleStats(t.registry.handleOf(insertCharacter()), t.newNoble());
                        t.olympiad.updateMonthlyData();
                    }),
                    Named.of(
                            "olympiad_nobles and olympiad_nobles_eom: delete of a deleted character",
                            t -> t.olympiad.forgetCharacter(t.noble, t.registry.assignId(t.noble))));
        }

        @Test
        void save_shouldInsertTheStatus_whenTheDatabaseHasNone() {
            // A first start opens a competition period: its timers must lie ahead of the test clock.
            OlympiadConfig.OLYMPIAD_WPERIOD = Duration.ofDays(7).toMillis();
            OlympiadConfig.OLYMPIAD_CPERIOD = Duration.ofHours(1).toMillis();
            OlympiadConfig.OLYMPIAD_START_TIME = 23;
            JDBC.sql("DELETE FROM olympiad_status").update();
            final Olympiad firstStart = olympiad();
            WorldLoopExtension.runInPass(firstStart::load);

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(statusRows.findAll())
                    .containsExactlyElementsOf(WorldLoopExtension.callInPass(firstStart::statusRows));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(OLYMPIAD_ID));

            assertThat(actual).isFalse();
        }
    }
}
