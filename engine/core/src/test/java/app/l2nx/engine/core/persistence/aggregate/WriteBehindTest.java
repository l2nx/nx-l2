/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.loop.timer.TimeBase;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

class WriteBehindTest {
    private static final Instant WALL_START = Instant.parse("2026-12-04T12:00:00Z");
    private static final Duration INTERVAL = Duration.ofSeconds(30);
    // The offset of an aggregate inside its window is its id's low bits modulo the interval, in milliseconds.
    private static final UUID FIRST = new UUID(1, 2_000);
    private static final UUID SECOND = new UUID(2, 7_000);
    private static final UUID THIRD = new UUID(3, 9_000);
    private static final UUID FOURTH = new UUID(4, 11_000);
    // Marks the write of an unheld row among the aggregates a transaction wrote.
    private static final UUID UNHELD = new UUID(0, 0);

    private final ManualGameClock clock = new ManualGameClock(WALL_START, ZoneOffset.UTC);
    // Its monotonic clock stands still, so a stall of the test machine defers no timer to the next pass.
    private final Loop loop = new Loop(
            "test",
            clock,
            42,
            EngineProperties.defaults(),
            new SimpleMeterRegistry(SimpleConfig.DEFAULT, new MockClock()));
    private final Queue<Runnable> executor = new ArrayDeque<>();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AggregateWriter writer =
            new AggregateWriter(jdbc, mock(PlatformTransactionManager.class, RETURNS_MOCKS), executor::add, registry);
    private final InFlightAggregates inFlight = new InFlightAggregates();
    private final WriteBehind writeBehind =
            new WriteBehind(writer, inFlight, loop, INTERVAL, Duration.ofDays(1), registry);
    private final List<UUID> written = new ArrayList<>();
    private final List<List<UUID>> transactions = new ArrayList<>();
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private boolean failing;
    private boolean away;
    private int tried;

    private record TestAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "test";
        }
    }

    private final class RecordingWriter implements PartWriter<Integer> {
        private final UUID aggregateId;

        private RecordingWriter(UUID aggregateId) {
            this.aggregateId = aggregateId;
        }

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            tried++;
            if (away) {
                throw new DataAccessResourceFailureException("no connection", new SQLException("closed", "08006"));
            }
            if (failing) {
                throw new IllegalStateException("database down");
            }
            written.add(aggregateId);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @BeforeEach
    void bindLoop() {
        LoopBinding.bindToCurrentThread(loop);
    }

    private Map<String, Integer> registerChanged(UUID id) {
        final Map<String, Integer> memory = new HashMap<>(Map.of("level", 2));
        writeBehind.register(new TestAggregate(
                id,
                List.of(new AggregatePart<>(
                        "test_rows",
                        Map.of("level", 1),
                        () -> Map.copyOf(memory),
                        new RecordingWriter(id),
                        held -> Map.of("level", 1)))));
        return memory;
    }

    private void runPass() {
        loop.runPass(clock.gameMillis());
    }

    private void tickAt(long millis) {
        clock.advance(Duration.ofMillis(millis - (clock.wallClock().millis() - WALL_START.toEpochMilli())));
        runPass();
        runWrites();
    }

    private void runWrites() {
        while (!executor.isEmpty()) {
            final int before = written.size();
            executor.poll().run();
            transactions.add(List.copyOf(written.subList(before, written.size())));
        }
        runPass();
    }

    @Nested
    class DatabaseAway {
        private static final String QUESTION = "SELECT 1";

        @BeforeEach
        void loseTheDatabase() {
            away = true;
            doThrow(new DataAccessResourceFailureException("no connection"))
                    .when(jdbc)
                    .execute(QUESTION);
        }

        private void bringItBack() {
            away = false;
            doNothing().when(jdbc).execute(QUESTION);
        }

        @Test
        void window_shouldTryNoSave_whileTheDatabaseIsAway() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);
            assertThat(tried).isOne();
            assertThat(writer.isDatabaseAway()).isTrue();
            assertThat(writer.isDatabaseKnownToBeAway())
                    .as("before the question")
                    .isFalse();
            runWrites();
            assertThat(writer.isDatabaseKnownToBeAway())
                    .as("it was not answered")
                    .isTrue();

            for (int second = 3; second <= 60; second++) {
                tickAt(second * 1_000);
            }

            assertThat(tried).as("saves tried").isOne();
            // At once, and then after each pause.
            verify(jdbc, times(12)).execute(QUESTION);
            assertThat(writeBehind.unsavedAge()).isEqualTo(Duration.ofSeconds(58));
        }

        @Test
        void window_shouldSaveEverybodyAtTheOwnTime_whenTheDatabaseIsBack() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);
            tickAt(7_000);

            bringItBack();
            tickAt(12_000);
            assertThat(writer.isDatabaseAway()).isFalse();
            assertThat(writer.isDatabaseKnownToBeAway()).isFalse();
            assertThat(written).isEmpty();

            tickAt(32_000);
            assertThat(written).containsExactly(FIRST);
            tickAt(37_000);
            assertThat(written).containsExactly(FIRST, SECOND);
            assertThat(writeBehind.unsavedAge()).isZero();
        }

        @Test
        void save_shouldFailWithoutATry_whileTheDatabaseIsAway() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);

            writeBehind.save(SECOND, CommitMode.SYNCHRONOUS, outcomes::add);
            runWrites();

            assertThat(outcomes)
                    .singleElement()
                    .isInstanceOfSatisfying(
                            SaveOutcome.Failed.class,
                            failed -> assertThat(failed.tried()).isFalse());
            assertThat(tried).isOne();
            assertThat(inFlight.isInFlight(SECOND)).isFalse();
        }

        @Test
        void unsaved_shouldTellWhoseSaveWasTriedLast_whenTheServerStops() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);

            writeBehind.saveAll(() -> {});
            runWrites();

            final Map<UUID, Throwable> failures = new HashMap<>();
            writeBehind.unsaved().forEach(unsaved -> failures.put(unsaved.id(), unsaved.failure()));
            assertThat(failures.get(FIRST))
                    .as("may have committed")
                    .isInstanceOf(DataAccessResourceFailureException.class);
            assertThat(failures.get(SECOND))
                    .as("never tried")
                    .isInstanceOf(AggregateWriter.DatabaseAwayException.class);
        }

        @Test
        void unsaved_shouldTellThatALinkedSaveWasTried_ofEachOfItsMembers() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();

            writeBehind.saveAll(() -> {});
            runWrites();

            assertThat(writeBehind.unsaved())
                    .hasSize(2)
                    .allSatisfy(unsaved ->
                            assertThat(unsaved.failure()).isInstanceOf(DataAccessResourceFailureException.class));
        }

        @Test
        void unsaved_shouldTellThatAReconcilingSaveWasTried() {
            registerChanged(FIRST);
            writeBehind.reconcileNext(FIRST);
            tickAt(2_000);
            assertThat(tried).isOne();

            writeBehind.saveAll(() -> {});
            runWrites();

            assertThat(writeBehind.unsaved())
                    .singleElement()
                    .satisfies(unsaved ->
                            assertThat(unsaved.failure()).isInstanceOf(DataAccessResourceFailureException.class));
        }

        @Test
        void link_shouldWriteTheGroup_onceTheDatabaseIsBack() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);

            writeBehind.link(List.of(FIRST, SECOND), List.of());
            tickAt(6_000);
            assertThat(tried).isOne();
            bringItBack();
            tickAt(12_000);
            tickAt(17_000);

            assertThat(written).containsExactlyInAnyOrder(FIRST, SECOND);
        }

        @Test
        void link_shouldKeepItsOwnPause_whenTheDatabaseAnswersAtOnce() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            doNothing().when(jdbc).execute(QUESTION);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();
            // The question.
            runWrites();
            assertThat(written).isEmpty();
            assertThat(writer.isDatabaseAway()).isFalse();
            away = false;

            tickAt(1_000);

            assertThat(written).containsExactlyInAnyOrder(FIRST, SECOND);
        }

        @Test
        void hold_shouldRefuse_whileTheDatabaseIsAway() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            tickAt(2_000);
            final List<String> answers = new ArrayList<>();

            writeBehind.hold(Set.of(SECOND), () -> answers.add("held"), () -> answers.add("refused"));

            assertThat(answers).containsExactly("refused");
            assertThat(inFlight.isInFlight(SECOND)).isFalse();
        }
    }

    @Nested
    class Window {
        @Test
        void window_shouldStagger_byAggregateId() {
            registerChanged(FIRST);
            registerChanged(SECOND);

            tickAt(1_999);
            assertThat(written).isEmpty();

            tickAt(2_000);
            assertThat(written).containsExactly(FIRST);

            tickAt(7_000);
            assertThat(written).containsExactly(FIRST, SECOND);
        }

        // The worst login storm: 10,000 characters registered in one pass.
        @Test
        void window_shouldSpreadTheDiffs_whenManyAggregatesRegisterTogether() {
            final SplittableRandom ids = new SplittableRandom(42);
            final int[] diffs = new int[1];
            for (int i = 0; i < 10_000; i++) {
                writeBehind.register(new TestAggregate(
                        new UUID(ids.nextLong(), ids.nextLong()),
                        List.of(new AggregatePart<>(
                                "test_rows",
                                Map.of("level", 1),
                                () -> {
                                    diffs[0]++;
                                    return Map.of("level", 1);
                                },
                                new RecordingWriter(FIRST),
                                held -> Map.of("level", 1)))));
            }

            int most = 0;
            // One millisecond short of the window, so that nobody comes due twice.
            for (int millis = 9; millis < 30_000; millis += 10) {
                final int before = diffs[0];
                clock.advance(Duration.ofMillis(millis == 9 ? 9 : 10));
                runPass();
                most = Math.max(most, diffs[0] - before);
            }

            assertThat(diffs[0]).as("each saved once per window").isEqualTo(10_000);
            assertThat(most).as("diffs of the fullest pass, 3.3 on average").isLessThanOrEqualTo(20);
        }

        @Test
        void window_shouldNotSaveAnUnregisteredAggregate() {
            registerChanged(FIRST);
            writeBehind.unregister(FIRST);

            tickAt(2_000);

            assertThat(written).isEmpty();
            assertThat(loop.timers(TimeBase.GAME).size()).isZero();
        }

        @Test
        void window_shouldSkip_whenInFlight() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);

            tickAt(2_000);
            assertThat(written).isEmpty();

            inFlight.end(FIRST);
            tickAt(3_000);
            assertThat(written).containsExactly(FIRST);
            assertThat(inFlight.isInFlight(FIRST)).isFalse();
        }

        @Test
        void window_shouldSaveOncePerWindow_afterAWriteInFlightForSeveralWindows() {
            final Map<String, Integer> memory = registerChanged(FIRST);
            inFlight.tryBegin(FIRST);
            tickAt(2_000);
            tickAt(122_000);
            inFlight.end(FIRST);
            tickAt(123_000);

            memory.put("level", 3);
            tickAt(124_000);
            tickAt(151_999);
            assertThat(written).containsExactly(FIRST);

            tickAt(152_000);
            assertThat(written).containsExactly(FIRST, FIRST);
        }

        @Test
        void window_shouldDoNoWrite_whenDiffEmpty() {
            registerChanged(FIRST).put("level", 1);

            tickAt(2_000);

            assertThat(executor).isEmpty();
            assertThat(inFlight.isInFlight(FIRST)).isFalse();
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldWaitForValueTransaction() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);

            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, outcomes::add);
            runWrites();
            assertThat(written).isEmpty();

            inFlight.end(FIRST);
            runWrites();
            assertThat(written).containsExactly(FIRST);
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(inFlight.isInFlight(FIRST)).isFalse();
        }

        @Test
        void save_shouldWriteNothing_whenAnotherAggregateWasRegisteredUnderItsIdWhileItWaited() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);
            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, outcomes::add);

            writeBehind.unregister(FIRST);
            registerChanged(FIRST).put("level", 1);
            inFlight.end(FIRST);
            runWrites();

            assertThat(written).isEmpty();
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(inFlight.isInFlight(FIRST)).isFalse();
        }
    }

    @Nested
    class Hold {
        private final List<String> answers = new ArrayList<>();

        private void hold(UUID... ids) {
            writeBehind.hold(Set.of(ids), () -> answers.add("held"), () -> answers.add("refused"));
        }

        @Test
        void hold_shouldSaveWhatIsUnsavedInOneTransaction_beforeItAnswers() {
            registerChanged(FIRST);
            registerChanged(SECOND);

            hold(FIRST, SECOND);
            assertThat(answers).as("before the commit").isEmpty();
            runWrites();

            assertThat(transactions)
                    .singleElement()
                    .satisfies(rows -> assertThat(rows).containsExactlyInAnyOrder(FIRST, SECOND));
            assertThat(answers).containsExactly("held");
            assertThat(inFlight.aggregates()).containsExactlyInAnyOrder(FIRST, SECOND);
        }

        @Test
        void hold_shouldAnswerAtOnceWithoutAWrite_whenNothingIsUnsaved() {
            registerChanged(FIRST).put("level", 1);

            hold(FIRST, SECOND);

            assertThat(answers).containsExactly("held");
            assertThat(executor).isEmpty();
            assertThat(inFlight.aggregates()).containsExactlyInAnyOrder(FIRST, SECOND);
        }

        @Test
        void hold_shouldLeaveAChangeMadeAfterItToTheNextSave() {
            final Map<String, Integer> memory = registerChanged(FIRST);

            hold(FIRST);
            memory.put("level", 3);
            runWrites();

            assertThat(answers).containsExactly("held");
            assertThat(writeBehind.hasUnsavedChanges(FIRST)).isTrue();
        }

        @Test
        void hold_shouldRefuseAndHoldNone_whenAnotherWriteHasOne() {
            registerChanged(FIRST);
            inFlight.tryBegin(SECOND);

            hold(FIRST, SECOND);

            assertThat(answers).containsExactly("refused");
            assertThat(inFlight.aggregates()).containsExactly(SECOND);
        }

        @Test
        void hold_shouldRefuseAndHoldNone_whileOneWaitsInALinkedSave() {
            registerChanged(FIRST);
            inFlight.tryBegin(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();

            hold(FIRST);

            assertThat(answers).containsExactly("refused");
            assertThat(inFlight.aggregates()).containsExactly(SECOND);
        }

        @Test
        void hold_shouldRefuseAndHoldNone_whenTheSaveFailed_andReconcileNext() {
            registerChanged(FIRST);
            failing = true;

            hold(FIRST);
            runWrites();

            assertThat(answers).containsExactly("refused");
            assertThat(inFlight.aggregates()).isEmpty();

            failing = false;
            hold(FIRST);
            runWrites();

            assertThat(answers).containsExactly("refused", "held");
            assertThat(written).containsExactly(FIRST);
        }

        @Test
        void hold_shouldRefuseAndHoldNone_whenMemoryDoesNotTakeTheCommit() {
            final MovableRows<String, Integer> rows = mock();
            doThrow(new IllegalStateException("broken")).when(rows).committed(any(), any());
            writeBehind.register(new TestAggregate(
                    FIRST,
                    List.of(new AggregatePart<>(
                            "test_rows",
                            Map.of("level", 1),
                            () -> Snapshot.of(Map.of("level", 2)),
                            new RecordingWriter(FIRST),
                            held -> Map.of("level", 2),
                            rows,
                            () -> null))));

            hold(FIRST);
            runWrites();

            assertThat(answers).containsExactly("refused");
            assertThat(inFlight.aggregates()).isEmpty();
        }

        @Test
        void save_shouldWaitForTheEndOfTheHold_soThatALogoutWritesLast() {
            final Map<String, Integer> memory = registerChanged(FIRST);
            hold(FIRST);
            memory.put("level", 3);
            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, outcomes::add);

            runWrites();
            assertThat(outcomes).as("while held").isEmpty();

            writeBehind.end(Set.of(FIRST));
            runWrites();
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(transactions).containsExactly(List.of(FIRST), List.of(FIRST));
        }

        @Test
        void link_shouldWaitForTheEndOfTheHold() {
            registerChanged(FIRST).put("level", 1);
            registerChanged(SECOND);
            hold(FIRST);
            writeBehind.link(List.of(FIRST, SECOND), List.of());

            runPass();
            assertThat(executor).as("while held").isEmpty();

            writeBehind.end(Set.of(FIRST));
            runWrites();
            assertThat(transactions).containsExactly(List.of(SECOND));
        }
    }

    @Nested
    class Outcome {
        @Test
        void outcome_shouldKeepSavedRows_whenFailed() {
            registerChanged(FIRST);
            failing = true;
            tickAt(2_000);
            assertThat(inFlight.isInFlight(FIRST)).isFalse();

            failing = false;
            tickAt(32_000);
            assertThat(written).containsExactly(FIRST);

            tickAt(62_000);
            assertThat(written).containsExactly(FIRST);
        }
    }

    @Nested
    class EndWindows {
        @Test
        void endWindows_shouldLeaveEveryChangeToTheLastSaves() {
            registerChanged(FIRST);

            writeBehind.endWindows();
            clock.advance(Duration.ofMinutes(2));
            runWrites();
            assertThat(written).isEmpty();

            writeBehind.saveAll(() -> {});
            runWrites();
            assertThat(written).containsExactly(FIRST);
        }
    }

    @Nested
    class SaveAll {
        @Test
        void saveAll_shouldRetryUntilCommitted() {
            registerChanged(FIRST);
            final List<String> done = new ArrayList<>();
            failing = true;

            writeBehind.saveAll(() -> done.add("all saved"));
            runWrites();
            assertThat(done).isEmpty();

            failing = false;
            clock.advance(Duration.ofSeconds(1));
            runWrites();
            runWrites();
            assertThat(written).containsExactly(FIRST);
            assertThat(done).containsExactly("all saved");
        }

        @Test
        void saveAll_shouldCountAnAggregateUnregisteredWhileItsSaveWaited_withoutWritingIt() {
            registerChanged(FIRST);
            final List<String> done = new ArrayList<>();
            inFlight.tryBegin(FIRST);
            writeBehind.saveAll(() -> done.add("all saved"));

            writeBehind.unregister(FIRST);
            inFlight.end(FIRST);
            runWrites();

            assertThat(written).isEmpty();
            assertThat(done).containsExactly("all saved");
        }

        /** The caller unregisters everybody next: written after that, the group would lack the character. */
        @Test
        void startLastSaves_shouldNeverStartAGroupThatStillWaits() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);
            writeBehind.link(List.of(FIRST), List.of(unheldRow()));
            runPass();

            writeBehind.startLastSaves();
            writeBehind.unregister(FIRST);
            inFlight.end(FIRST);
            runWrites();

            assertThat(written).isEmpty();
        }

        @Test
        void startLastSaves_shouldStartAGroupLinkedInTheSameTask() {
            registerChanged(FIRST);
            writeBehind.link(List.of(FIRST), List.of(unheldRow()));

            writeBehind.startLastSaves();
            writeBehind.unregister(FIRST);
            runWrites();

            assertThat(transactions).containsExactly(List.of(FIRST, UNHELD));
        }

        private UnheldRow unheldRow() {
            final UnheldRow row = mock(UnheldRow.class);
            when(row.id()).thenReturn(UNHELD);
            when(row.freeze(anyBoolean())).thenReturn(() -> {
                written.add(UNHELD);
                return () -> {};
            });
            return row;
        }

        @Test
        void saveAll_shouldRunAtOnce_whenNothingIsRegistered() {
            final List<String> done = new ArrayList<>();

            writeBehind.saveAll(() -> done.add("all saved"));

            assertThat(done).containsExactly("all saved");
        }
    }

    @Nested
    class UnsavedAge {
        @Test
        void unsavedAge_shouldGrow_whileFailing() {
            registerChanged(FIRST);
            assertThat(writeBehind.unsavedAge()).isZero();
            failing = true;

            tickAt(2_000);
            tickAt(32_000);
            assertThat(writeBehind.unsavedAge()).isEqualTo(Duration.ofSeconds(30));

            failing = false;
            tickAt(62_000);
            assertThat(writeBehind.unsavedAge()).isZero();
        }
    }

    @Nested
    class Reconcile {
        private final Map<String, Integer> table = new HashMap<>(Map.of("level", 1));
        private final Map<String, Integer> memory = new HashMap<>(Map.of("level", 2, "exp", 5));
        private final List<String> statements = new ArrayList<>();
        private boolean acknowledgementLost = true;

        private record Stat(String name, int value) {}

        /** A table without transactions: what a writer applied stays, as after a commit whose answer was lost. */
        private final class TableWriter implements PartWriter<Stat> {
            @Override
            public List<Stat> insert(List<Stat> rows) {
                for (Stat row : rows) {
                    if (table.containsKey(row.name())) {
                        throw new DuplicateKeyException(row.name());
                    }
                    table.put(row.name(), row.value());
                    statements.add("insert " + row.name());
                }
                if (acknowledgementLost) {
                    acknowledgementLost = false;
                    throw new IllegalStateException("connection lost after the commit");
                }
                return rows;
            }

            @Override
            public List<Stat> update(List<Stat> rows) {
                rows.forEach(row -> {
                    table.put(row.name(), row.value());
                    statements.add("update " + row.name());
                });
                return rows;
            }

            @Override
            public void delete(Collection<Stat> rows) {
                rows.forEach(row -> table.remove(row.name()));
            }
        }

        private static Map<String, Stat> stats(Map<String, Integer> values) {
            final Map<String, Stat> rows = new HashMap<>();
            values.forEach((name, value) -> rows.put(name, new Stat(name, value)));
            return Map.copyOf(rows);
        }

        @BeforeEach
        void register() {
            writeBehind.register(new TestAggregate(
                    FIRST,
                    List.of(new AggregatePart<>("stats", stats(table), () -> stats(memory), new TableWriter(), held -> {
                        statements.add("read");
                        return stats(table);
                    }))));
        }

        @Test
        void save_shouldDiffAgainstTheDatabaseRows_whenTheLastSaveFailed() {
            tickAt(2_000);
            assertThat(table).isEqualTo(Map.of("level", 1, "exp", 5));
            memory.put("exp", 6);
            statements.clear();

            tickAt(32_000);

            assertThat(statements).containsExactlyInAnyOrder("read", "update level", "update exp");
            assertThat(table).isEqualTo(Map.of("level", 2, "exp", 6));
            assertThat(writeBehind.unsavedAge()).isZero();
        }

        @Test
        void save_shouldDiffAgainstTheSavedRowsAgain_afterTheReconciledSaveCommitted() {
            tickAt(2_000);
            tickAt(32_000);
            memory.put("level", 3);
            statements.clear();

            tickAt(62_000);

            assertThat(statements).containsExactly("update level");
            assertThat(table).isEqualTo(Map.of("level", 3, "exp", 5));
        }

        // Memory went back before the statement's answer: against the saved rows there is nothing to write.
        @Test
        void save_shouldDiffAgainstTheDatabaseRows_whenAStatementBesideTheSavesHasChangedThem() {
            tickAt(2_000);
            tickAt(32_000);
            table.put("level", 9);
            statements.clear();

            writeBehind.reconcileNext(FIRST);
            tickAt(62_000);

            assertThat(statements).containsExactly("read", "update level");
            assertThat(table).isEqualTo(memory);
        }
    }

    @Nested
    class RowsAsWritten {
        private final Map<String, Long> versions = new HashMap<>(Map.of("sword", 1L));
        private final Map<String, Integer> counts = new HashMap<>(Map.of("sword", 1));
        private final List<Map<String, Item>> hooked = new ArrayList<>();

        private record Item(int count, long version) {}

        private final class VersionWriter implements PartWriter<Item> {
            @Override
            public List<Item> insert(List<Item> rows) {
                return update(rows);
            }

            @Override
            public List<Item> update(List<Item> rows) {
                written.add(FIRST);
                return rows.stream()
                        .map(row -> new Item(row.count(), row.version() + 1))
                        .toList();
            }

            @Override
            public void delete(Collection<Item> rows) {}
        }

        private Map<String, Item> items() {
            return Map.of("sword", new Item(counts.get("sword"), versions.get("sword")));
        }

        @BeforeEach
        void register() {
            writeBehind.register(new TestAggregate(
                    FIRST,
                    List.of(new AggregatePart<>(
                            "items",
                            items(),
                            () -> Snapshot.of(items()),
                            new VersionWriter(),
                            held -> Map.of(),
                            new MovableRows<>() {
                                @Override
                                public Set<String> destroyed() {
                                    return new HashSet<>();
                                }

                                @Override
                                public boolean isGone(Item memory) {
                                    throw new AssertionError("Only a refused row asks for less");
                                }

                                @Override
                                public List<Item> bases(Item memory, Item stored) {
                                    return List.of(memory);
                                }

                                @Override
                                public Item rebase(Item memory, Item stored) {
                                    return memory;
                                }

                                @Override
                                public void committed(Map<String, Item> rows, Set<String> deleted) {
                                    hooked.add(rows);
                                    rows.forEach((name, row) -> versions.put(name, row.version()));
                                }

                                @Override
                                public Item storedRow(String destroyed) {
                                    return null;
                                }
                            },
                            () -> null))));
        }

        @Test
        void save_shouldHandTheRowsAsWrittenToTheCommitHook() {
            counts.put("sword", 2);

            tickAt(2_000);
            tickAt(32_000);

            assertThat(hooked).first().isEqualTo(Map.of("sword", new Item(2, 2)));
            assertThat(written).containsExactly(FIRST);
        }
    }

    @Nested
    class Link {
        // As the driver reads it: the fields of the answer, each named by its first letter.
        private static final ServerErrorMessage REFUSAL =
                new ServerErrorMessage("SERROR\0C23514\0Mrefused\0titems\0nitems_count_check\0");

        private final List<Boolean> reconciled = new ArrayList<>();
        private final List<String> hooks = new ArrayList<>();

        private final UnheldRow unheld = new UnheldRow() {
            @Override
            public UUID id() {
                return UNHELD;
            }

            @Override
            public Write freeze(boolean reconcile) {
                reconciled.add(reconcile);
                return () -> {
                    if (failing) {
                        throw new IllegalStateException("database down");
                    }
                    written.add(UNHELD);
                    return () -> hooks.add("version taken");
                };
            }
        };

        @Test
        void link_shouldSaveTheAggregatesAndUnheldRowsInOneSynchronousTransaction_beforeTheirWindows() {
            registerChanged(FIRST);
            registerChanged(SECOND);

            writeBehind.link(List.of(FIRST, SECOND), List.of(unheld));
            runPass();
            runWrites();

            assertThat(transactions).containsExactly(List.of(FIRST, SECOND, UNHELD));
            assertThat(hooks).containsExactly("version taken");
            verify(jdbc, never()).execute(AggregateWriter.PERIODIC_SETTINGS);
        }

        @Test
        void link_shouldSaveTheLinksOfOneTask_inOneTransaction() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);

            loop.execute(() -> {
                writeBehind.link(List.of(FIRST, SECOND), List.of());
                writeBehind.link(List.of(FIRST, SECOND), List.of());
                writeBehind.link(List.of(SECOND, THIRD), List.of());
            });
            runPass();
            runWrites();

            assertThat(transactions).containsExactly(List.of(FIRST, SECOND, THIRD));
        }

        @Test
        void link_shouldRetryTheGroupTogether_whenTheLinkedSaveFailed() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of(unheld));
            runPass();
            runWrites();

            failing = false;
            tickAt(1_000);
            tickAt(2_000);
            tickAt(7_000);

            assertThat(transactions).containsExactly(List.of(), List.of(FIRST, SECOND, UNHELD));
            assertThat(reconciled).containsExactly(false, true);
            assertThat(hooks).containsExactly("version taken");
        }

        /** The lost answer may be about the unheld row too: it was the member's before the move. */
        @Test
        void link_shouldReconcileTheUnheldRow_whenAMemberFailedAloneBefore() {
            registerChanged(FIRST);
            failing = true;
            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, outcomes::add);
            runWrites();
            failing = false;

            writeBehind.link(List.of(FIRST), List.of(unheld));
            runPass();
            runWrites();

            assertThat(reconciled).containsExactly(true);
        }

        @Test
        void link_shouldMergeTheGroups_whenALinkTouchesAMemberOfAFailedGroup() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();

            failing = false;
            writeBehind.link(List.of(SECOND, THIRD), List.of());
            runPass();
            runWrites();
            tickAt(1_000);

            assertThat(transactions).containsExactly(List.of(), List.of(FIRST, SECOND, THIRD));
        }

        @Test
        void window_shouldNotSaveAMemberAlone_whileItsGroupWaitsForAnotherMember() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            inFlight.tryBegin(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();

            tickAt(2_000);
            assertThat(written).isEmpty();

            inFlight.end(SECOND);
            runWrites();
            assertThat(transactions).containsExactly(List.of(FIRST, SECOND));
        }

        @Test
        void save_shouldJoinTheGroupOfTheAggregate_whenItsLinkedSaveFailed() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();

            failing = false;
            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, outcomes::add);
            runWrites();
            assertThat(outcomes).isEmpty();

            tickAt(1_000);
            assertThat(transactions).containsExactly(List.of(), List.of(FIRST, SECOND));
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(inFlight.aggregates()).isEmpty();
        }

        @Test
        void link_shouldSkipAMember_whenItWasUnregisteredBeforeTheSave() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());

            writeBehind.unregister(SECOND);
            runPass();
            runWrites();

            assertThat(transactions).containsExactly(List.of(FIRST));
            assertThat(inFlight.aggregates()).isEmpty();
        }

        @Test
        void link_shouldSaveUnrelatedMovesOfOneTask_inSeparateTransactions() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);

            loop.execute(() -> {
                writeBehind.link(List.of(FIRST, SECOND), List.of());
                writeBehind.link(List.of(THIRD), List.of(unheld));
            });
            runPass();
            runWrites();

            assertThat(transactions).containsExactlyInAnyOrder(List.of(FIRST, SECOND), List.of(THIRD, UNHELD));
        }

        @Test
        void link_shouldMergeWithTheGroupHoldingTheUnheldRow_whenALaterPassLinksIt() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            inFlight.tryBegin(FIRST);
            writeBehind.link(List.of(FIRST), List.of(unheld));
            runPass();

            writeBehind.link(List.of(SECOND), List.of(unheld));
            runPass();
            runWrites();
            assertThat(written).isEmpty();

            inFlight.end(FIRST);
            runWrites();
            assertThat(transactions).containsExactly(List.of(FIRST, SECOND, UNHELD));
        }

        @Test
        void link_shouldKeepTheRetryPause_whenTheFailedGroupMergesIntoAGroupWaitingForIt() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            writeBehind.link(List.of(SECOND, THIRD), List.of());
            runPass();
            runWrites();
            assertThat(transactions).containsExactly(List.of());

            failing = false;
            tickAt(999);
            assertThat(transactions).containsExactly(List.of());

            tickAt(1_000);
            assertThat(transactions).containsExactly(List.of(), List.of(SECOND, THIRD, FIRST));
        }

        /** Written without the failed group, one of them would hold only its end of a move. */
        @Test
        void link_shouldSaveTheFailedGroupWithEveryGroupThatLinkedAMemberMeanwhile() {
            List.of(FIRST, SECOND, THIRD, FOURTH).forEach(id -> registerChanged(id));
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            writeBehind.link(List.of(FIRST, THIRD), List.of());
            writeBehind.link(List.of(SECOND, FOURTH), List.of());
            runPass();
            executor.poll().run();
            failing = false;
            runPass();
            runWrites();

            tickAt(1_000);

            assertThat(transactions)
                    .singleElement()
                    .satisfies(rows -> assertThat(rows).containsExactlyInAnyOrder(FIRST, SECOND, THIRD, FOURTH));
        }

        @Test
        void link_shouldSaveTheFailedGroupWithEveryGroupThatLinkedAnUnheldRowOfItMeanwhile() {
            final UnheldRow other = mock(UnheldRow.class);
            when(other.id()).thenReturn(new UUID(0, 1));
            when(other.freeze(anyBoolean())).thenReturn(() -> () -> {});
            registerChanged(FIRST);
            registerChanged(SECOND);
            failing = true;
            writeBehind.link(List.of(), List.of(unheld, other));
            runPass();
            writeBehind.link(List.of(FIRST), List.of(unheld));
            writeBehind.link(List.of(SECOND), List.of(other));
            runPass();
            executor.poll().run();
            failing = false;
            runPass();
            runWrites();

            tickAt(1_000);

            assertThat(transactions)
                    .singleElement()
                    .satisfies(rows -> assertThat(rows).containsExactlyInAnyOrder(FIRST, SECOND, UNHELD));
        }

        /** A logout that fails must not keep the others who wait for the same save. */
        @Test
        void save_shouldAnswerEveryoneWhoWaitsForTheGroup_whenOneOfThemThrows() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            writeBehind.save(FIRST, CommitMode.SYNCHRONOUS, _ -> {
                throw new IllegalStateException("a logout failed");
            });
            writeBehind.save(SECOND, CommitMode.SYNCHRONOUS, outcomes::add);
            runPass();
            runWrites();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        }

        @Test
        void link_shouldLetGoOfEveryMember_whenWaitingWorkLinksOneOfThemAfterTheFailure() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            inFlight.whenIdle(FIRST, () -> writeBehind.link(List.of(FIRST, THIRD), List.of()));
            runWrites();
            assertThat(inFlight.aggregates()).isEmpty();

            failing = false;
            tickAt(1_000);

            assertThat(transactions).containsExactly(List.of(), List.of(FIRST, SECOND, THIRD));
        }

        /** Whoever trades with a member of the failed group waits with it. */
        @Test
        void link_shouldSaveEverybodyWithinFiveSeconds_whenTheDatabaseAnswersAgain() {
            final int outage = 32_000;
            registerChanged(FIRST);
            registerChanged(SECOND);
            registerChanged(THIRD);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            for (int millis = 0; millis <= outage; millis += 500) {
                if (millis == 10_000) {
                    writeBehind.link(List.of(SECOND, THIRD), List.of());
                }
                tickAt(millis);
            }
            assertThat(written).isEmpty();

            failing = false;
            for (int millis = outage + 500; millis <= outage + 5_000; millis += 500) {
                tickAt(millis);
            }

            assertThat(written).containsExactlyInAnyOrder(FIRST, SECOND, THIRD);
        }

        @Test
        void window_shouldNotStartAFailedGroup_beforeItsPauseEnds() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();
            tickAt(1_000);
            assertThat(transactions).hasSize(2);

            tickAt(2_000);
            assertThat(transactions).hasSize(2);

            failing = false;
            tickAt(6_000);
            assertThat(transactions).containsExactly(List.of(), List.of(), List.of(FIRST, SECOND));
        }

        @Test
        void link_shouldSaveTheTradersAndLetThemGo_whenTheDatabaseRefusesARowForEver() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of(new UnheldRow() {
                @Override
                public UUID id() {
                    return UNHELD;
                }

                @Override
                public Write freeze(boolean reconcile) {
                    return () -> {
                        throw new DataIntegrityViolationException("refused", new PSQLException(REFUSAL));
                    };
                }
            }));
            runPass();
            runWrites();
            assertThat(writeBehind.isLinked(FIRST)).isTrue();

            tickAt(1_000);

            assertThat(writeBehind.isLinked(FIRST)).isFalse();
            assertThat(inFlight.aggregates()).isEmpty();
            assertThat(writeBehind.hasUnsavedChanges(FIRST)).isFalse();
            assertThat(writeBehind.hasUnsavedChanges(SECOND)).isFalse();
        }

        @Test
        void window_shouldTryARefusedValueAgain_thoughMemoryStayed() {
            final boolean[] refusing = {true};
            final List<Level> taken = new ArrayList<>();
            final PartWriter<Level> levels = new PartWriter<>() {
                @Override
                public List<Level> insert(List<Level> rows) {
                    return update(rows);
                }

                @Override
                public List<Level> update(List<Level> rows) {
                    if (refusing[0] && rows.contains(new Level(2))) {
                        throw new DataIntegrityViolationException("refused", new PSQLException(REFUSAL));
                    }
                    taken.addAll(rows);
                    return rows;
                }

                @Override
                public void delete(Collection<Level> rows) {}
            };
            writeBehind.register(new TestAggregate(
                    FIRST,
                    List.of(new AggregatePart<>(
                            "levels",
                            Map.of("level", new Level(1)),
                            () -> Map.of("level", new Level(2)),
                            levels,
                            _ -> Map.of("level", new Level(1))))));
            tickAt(2_000);
            tickAt(32_000);
            assertThat(writeBehind.hasUnsavedChanges(FIRST)).isFalse();
            assertThat(taken).doesNotContain(new Level(2));

            refusing[0] = false;
            tickAt(62_000);

            assertThat(taken).contains(new Level(2));
        }

        private record Level(int value) {}

        @Test
        void saveAll_shouldWaitForAGroupOfUnheldRowsOnly_untilItCommitted() {
            final List<String> done = new ArrayList<>();
            failing = true;
            writeBehind.link(List.of(), List.of(unheld));
            runPass();
            runWrites();

            writeBehind.saveAll(() -> done.add("all saved"));
            runWrites();
            assertThat(done).isEmpty();

            failing = false;
            tickAt(1_000);
            assertThat(done).containsExactly("all saved");
            assertThat(transactions).containsExactly(List.of(), List.of(UNHELD));
        }

        /** Its caller unregisters the aggregates next: the move would then be written without this end. */
        @Test
        void saveAll_shouldWaitForAMoveMadeMeanwhile_beforeItTellsThatAllIsSaved() {
            registerChanged(FIRST);
            final List<String> done = new ArrayList<>();
            writeBehind.saveAll(() -> done.add("all saved"));
            registerChanged(SECOND);

            writeBehind.link(List.of(FIRST, SECOND), List.of(unheld));
            runWrites();
            assertThat(written).as("the last save itself").containsExactly(FIRST);
            assertThat(done).isEmpty();

            runWrites();
            assertThat(transactions).last().isEqualTo(List.of(SECOND, UNHELD));
            assertThat(done).containsExactly("all saved");
        }

        @Test
        void linkUnheld_shouldLeaveTheRowToItsPendingGroup_insteadOfWritingIt() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);
            writeBehind.link(List.of(FIRST), List.of(unheld));
            runPass();

            final boolean actual = writeBehind.linkUnheld(List.of(), unheld);
            runPass();
            runWrites();
            assertThat(actual).isTrue();
            assertThat(written).isEmpty();

            inFlight.end(FIRST);
            runWrites();
            assertThat(transactions).containsExactly(List.of(FIRST, UNHELD));
        }

        @Test
        void linkUnheld_shouldWriteTheRowAgainAfterItsWritingGroup() {
            registerChanged(FIRST);
            writeBehind.link(List.of(FIRST), List.of(unheld));
            runPass();

            final boolean actual = writeBehind.linkUnheld(List.of(), unheld);
            runPass();
            assertThat(executor).hasSize(1);
            runWrites();
            runWrites();

            assertThat(actual).isTrue();
            assertThat(transactions).containsExactly(List.of(FIRST, UNHELD), List.of(UNHELD));
        }

        @Test
        void isBehind_shouldCountTheRowsUntilTheirCommit() {
            final List<UnheldRow> rows = new ArrayList<>();
            for (int i = 1; i < WriteBehind.MANY_UNHELD_ROWS; i++) {
                rows.add(keyed("row " + i, "", new ArrayList<>()));
            }
            writeBehind.link(List.of(), rows);
            assertThat(writeBehind.isBehind()).isFalse();

            writeBehind.link(List.of(), List.of(unheld));
            assertThat(writeBehind.isBehind()).isTrue();
            runPass();
            assertThat(executor).as("in the database").isNotEmpty();
            assertThat(writeBehind.isBehind()).isTrue();

            runWrites();
            assertThat(writeBehind.isBehind()).isFalse();
        }

        @Test
        void linkUnheld_shouldLeaveTheWriteToTheCaller_whenNoMoveRunsAndNoGroupHoldsTheRow() {
            registerChanged(FIRST);

            assertThat(writeBehind.linkUnheld(List.of(FIRST), unheld)).isFalse();
            runPass();
            assertThat(executor).isEmpty();
        }

        @Test
        void move_shouldLinkTheUnheldRowsWrittenDuringIt_withTheHoldersItLinked() {
            registerChanged(FIRST);

            writeBehind.move(() -> {
                writeBehind.link(List.of(FIRST), List.of());
                writeBehind.linkUnheld(List.of(), unheld);
            });
            runPass();
            runWrites();

            assertThat(transactions).containsExactly(List.of(FIRST, UNHELD));
        }

        @Test
        void move_shouldLinkNothing_whenItTouchedOneHolderOnly() {
            registerChanged(FIRST);

            writeBehind.move(() -> writeBehind.link(List.of(FIRST), List.of()));
            runPass();

            assertThat(executor).isEmpty();
            assertThat(writeBehind.isLinked(FIRST)).isFalse();
        }

        @Test
        void isLinked_shouldHoldAMember_untilItsGroupStarts() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            inFlight.tryBegin(SECOND);
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            assertThat(writeBehind.isLinked(FIRST)).isTrue();

            inFlight.end(SECOND);
            runWrites();
            assertThat(writeBehind.isLinked(FIRST)).isFalse();
        }

        /** A write of a record equal by its key, as a bid row: the one linked last is written. */
        private UnheldRow keyed(String key, String value, List<String> values) {
            return new UnheldRow() {
                @Override
                public UUID id() {
                    return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
                }

                @Override
                public Write freeze(boolean reconcile) {
                    return () -> {
                        values.add(value);
                        return () -> {};
                    };
                }

                @Override
                public boolean equals(Object other) {
                    return (other instanceof UnheldRow) && (other.hashCode() == hashCode());
                }

                @Override
                public int hashCode() {
                    return key.hashCode();
                }
            };
        }

        @Test
        void link_shouldWriteTheRowLinkedLast_whenItsKeyIsWrittenAgainBeforeItsGroupStarts() {
            registerChanged(FIRST);
            inFlight.tryBegin(FIRST);
            final List<String> values = new ArrayList<>();
            writeBehind.link(List.of(FIRST), List.of(keyed("bid", "100 adena", values)));
            runPass();

            writeBehind.link(List.of(), List.of(keyed("bid", "200 adena", values)));
            runPass();
            inFlight.end(FIRST);
            runWrites();

            assertThat(values).containsExactly("200 adena");
        }

        @Test
        void linkedMembers_shouldCountTheMembersOfEachTry() {
            registerChanged(FIRST);
            registerChanged(SECOND);
            failing = true;
            writeBehind.link(List.of(FIRST, SECOND), List.of());
            runPass();
            runWrites();
            failing = false;
            tickAt(1_500);

            assertThat(linkedMembers(false)).isEqualTo(2);
            assertThat(linkedMembers(true)).isEqualTo(2);
        }

        private double linkedMembers(boolean repeated) {
            return registry.get(WriteBehind.LINKED_MEMBERS)
                    .tag(WriteBehind.REPEATED_TAG, Boolean.toString(repeated))
                    .summary()
                    .max();
        }

        @Test
        void unsavedAge_shouldCountAFailingGroup_withoutRegisteredMembers() {
            failing = true;
            writeBehind.link(List.of(), List.of(unheld));
            runPass();
            runWrites();

            tickAt(30_000);

            assertThat(writeBehind.unsavedAge()).isEqualTo(Duration.ofSeconds(30));
        }
    }
}
