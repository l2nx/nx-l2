/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.withSettings;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AggregateWriterTest {
    private static final DataSource DATA_SOURCE = withTables();
    private static final JdbcTemplate JDBC = new JdbcTemplate(DATA_SOURCE);

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final AggregateWriter writer = writer(executor);
    private final UUID parentId = EntityIds.next();
    private final UUID childId = EntityIds.next();
    private final List<String> settings = new ArrayList<>();
    private final List<Boolean> readInTransaction = new ArrayList<>();

    private record ParentRow(UUID id) {}

    private record ChildRow(UUID id, UUID parentId) {}

    private record TestAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "test";
        }
    }

    private static final class ParentWriter implements PartWriter<ParentRow> {
        @Override
        public List<ParentRow> insert(List<ParentRow> rows) {
            JDBC.batchUpdate(
                    "INSERT INTO parent (id) VALUES (?)",
                    rows.stream().map(row -> new Object[] {row.id()}).toList());
            return rows;
        }

        @Override
        public List<ParentRow> update(List<ParentRow> rows) {
            return rows;
        }

        @Override
        public void delete(Collection<ParentRow> rows) {
            JDBC.update("DELETE FROM parent WHERE id = ANY(?)", (Object)
                    rows.stream().map(ParentRow::id).toArray(UUID[]::new));
        }
    }

    private static class ChildWriter implements PartWriter<ChildRow> {
        @Override
        public List<ChildRow> insert(List<ChildRow> rows) {
            JDBC.batchUpdate(
                    "INSERT INTO child (id, parent_id) VALUES (?, ?)",
                    rows.stream()
                            .map(row -> new Object[] {row.id(), row.parentId()})
                            .toList());
            return rows;
        }

        @Override
        public List<ChildRow> update(List<ChildRow> rows) {
            JDBC.batchUpdate(
                    "UPDATE child SET parent_id = ? WHERE id = ?",
                    rows.stream()
                            .map(row -> new Object[] {row.parentId(), row.id()})
                            .toList());
            return rows;
        }

        @Override
        public void delete(Collection<ChildRow> rows) {
            JDBC.update("DELETE FROM child WHERE id = ANY(?)", (Object)
                    rows.stream().map(ChildRow::id).toArray(UUID[]::new));
        }
    }

    private static DataSource withTables() {
        final DataSource dataSource = PostgresDatabase.createSchema(
                "aggregate_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        // Stand in for an aggregate's tables: the restricting foreign key fails a save that writes out of order.
        new JdbcTemplate(dataSource).execute("""
            CREATE TABLE parent (id uuid PRIMARY KEY);
            CREATE TABLE child (id uuid PRIMARY KEY, parent_id uuid NOT NULL REFERENCES parent ON DELETE RESTRICT,
                CONSTRAINT child_is_not_its_parent CHECK (id <> parent_id));
            CREATE TABLE late (id uuid PRIMARY KEY, value int NOT NULL);
            CREATE TABLE seat (id uuid PRIMARY KEY, number int NOT NULL,
                CONSTRAINT seat_number_key UNIQUE (number) DEFERRABLE INITIALLY DEFERRED);
            CREATE TABLE throne (id uuid PRIMARY KEY, number int NOT NULL,
                CONSTRAINT throne_number_key UNIQUE (number) DEFERRABLE INITIALLY DEFERRED);
            CREATE FUNCTION wait_at_commit() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN
                PERFORM pg_advisory_xact_lock(hashtextextended(NEW.id::text, 0));
                RETURN NULL;
            END
            $$;
            CREATE CONSTRAINT TRIGGER late_commit AFTER INSERT OR UPDATE ON late
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION wait_at_commit()
            """);
        return dataSource;
    }

    private AggregateWriter writer(ExecutorService tasks) {
        return new AggregateWriter(JDBC, new DataSourceTransactionManager(DATA_SOURCE), tasks, registry);
    }

    @AfterEach
    void stopExecutor() {
        executor.shutdownNow();
    }

    private TestAggregate aggregate(PartWriter<ChildRow> children) {
        return new TestAggregate(
                parentId,
                List.of(
                        new AggregatePart<>(
                                "parent",
                                Map.of(),
                                Map::<UUID, ParentRow>of,
                                new ParentWriter(),
                                held -> readParents()),
                        new AggregatePart<>(
                                "child", Map.of(), Map::<UUID, ChildRow>of, children, held -> readChildren())));
    }

    private Map<UUID, ParentRow> readParents() {
        readInTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
        return JDBC.queryForList("SELECT id FROM parent WHERE id = ?", UUID.class, parentId).stream()
                .collect(Collectors.toMap(id -> id, ParentRow::new));
    }

    private Map<UUID, ChildRow> readChildren() {
        readInTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
        return JDBC.queryForList("SELECT id FROM child WHERE parent_id = ?", UUID.class, parentId).stream()
                .collect(Collectors.toMap(id -> id, id -> new ChildRow(id, parentId)));
    }

    private List<RowChanges<?, ?>> inserts() {
        return List.of(
                RowChanges.of(Map.of(), Map.of(parentId, new ParentRow(parentId))),
                RowChanges.of(Map.of(), Map.of(childId, new ChildRow(childId, parentId))));
    }

    private List<RowChanges<?, ?>> deletes() {
        return List.of(
                RowChanges.of(Map.of(parentId, new ParentRow(parentId)), Map.of()),
                RowChanges.of(Map.of(childId, new ChildRow(childId, parentId)), Map.of()));
    }

    private SaveOutcome write(
            AggregateWriter target, TestAggregate aggregate, List<RowChanges<?, ?>> changes, CommitMode mode)
            throws Exception {
        final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
        target.write(aggregate, diffs(changes), mode, Runnable::run, (actual, written) -> outcome.complete(actual));
        return outcome.get(10, TimeUnit.SECONDS);
    }

    private static List<PartDiff<?, ?>> diffs(List<RowChanges<?, ?>> changes) {
        return changes.stream().<PartDiff<?, ?>>map(PartDiff::of).toList();
    }

    private SaveOutcome write(TestAggregate aggregate, List<RowChanges<?, ?>> changes) throws Exception {
        return write(writer, aggregate, changes, CommitMode.PERIODIC);
    }

    private static int rows(String table, UUID id) {
        return JDBC.queryForObject("SELECT count(*) FROM " + table + " WHERE id = ?", Integer.class, id);
    }

    private static ChildWriter childWriter(Consumer<Collection<ChildRow>> beforeInsert) {
        return new ChildWriter() {
            @Override
            public List<ChildRow> insert(List<ChildRow> rows) {
                beforeInsert.accept(rows);
                return super.insert(rows);
            }
        };
    }

    @Nested
    class Write {
        @Test
        void write_shouldCommitAllParts_inOneTransaction() throws Exception {
            final TestAggregate aggregate = aggregate(childWriter(rows -> {
                throw new IllegalStateException("broken writer");
            }));

            final SaveOutcome actual = write(aggregate, inserts());

            assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
            assertThat(rows("parent", parentId)).isZero();
        }

        @Test
        void write_shouldInsertParentBeforeChild_andDeleteChildBeforeParent() throws Exception {
            final TestAggregate aggregate = aggregate(new ChildWriter());

            assertThat(write(aggregate, inserts())).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("parent", parentId)).isOne();
            assertThat(rows("child", childId)).isOne();

            assertThat(write(aggregate, deletes())).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("parent", parentId)).isZero();
            assertThat(rows("child", childId)).isZero();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"PERIODIC, off", "SYNCHRONOUS, on"})
        void write_shouldUseAsynchronousCommit_whenPeriodic(CommitMode mode, String expected) throws Exception {
            final TestAggregate aggregate = aggregate(childWriter(rows -> {
                settings.add(JDBC.queryForObject("SHOW synchronous_commit", String.class));
            }));

            assertThat(write(writer, aggregate, inserts(), mode)).isInstanceOf(SaveOutcome.Committed.class);

            assertThat(settings).containsExactly(expected);
        }

        @Test
        void write_shouldDeliverFailed_whenConnectionKilled() throws Exception {
            final TestAggregate aggregate = aggregate(childWriter(rows -> {
                JDBC.queryForObject("SELECT pg_terminate_backend(pg_backend_pid())", Boolean.class);
            }));

            final SaveOutcome actual = write(aggregate, inserts());

            assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
            assertThat(rows("parent", parentId)).isZero();
            assertThat(rows("child", childId)).isZero();
        }

        @Test
        void write_shouldTryNoSave_untilTheDatabaseHasAnswered_whenItsConnectionWasLost() throws Exception {
            final TestAggregate aggregate = aggregate(new ChildWriter());
            write(
                    aggregate(childWriter(rows ->
                            JDBC.queryForObject("SELECT pg_terminate_backend(pg_backend_pid())", Boolean.class))),
                    inserts());
            assertThat(writer.isDatabaseAway()).isTrue();

            assertThat(write(aggregate, inserts()))
                    .isInstanceOfSatisfying(
                            SaveOutcome.Failed.class,
                            failed -> assertThat(failed.cause())
                                    .isInstanceOf(AggregateWriter.DatabaseAwayException.class));
            assertThat(rows("parent", parentId)).isZero();

            final CompletableFuture<Void> asked = new CompletableFuture<>();
            writer.askForTheDatabase(Runnable::run, () -> asked.complete(null));
            asked.get(10, TimeUnit.SECONDS);
            assertThat(writer.isDatabaseAway()).isFalse();
            assertThat(write(aggregate, inserts())).isInstanceOf(SaveOutcome.Committed.class);
        }

        @Test
        void write_shouldNotTakeTheDatabaseForAway_whenItRefusesARow() throws Exception {
            final List<RowChanges<?, ?>> childWithoutParent = List.of(
                    RowChanges.of(Map.of(), Map.of()),
                    RowChanges.of(Map.of(), Map.of(childId, new ChildRow(childId, parentId))));

            assertThat(write(aggregate(new ChildWriter()), childWithoutParent)).isInstanceOf(SaveOutcome.Failed.class);

            assertThat(writer.isDatabaseAway()).isFalse();
        }

        @Test
        void write_shouldDeliverFailedAndWarn_whenAnOptimisticLockFails() throws Exception {
            try (RecordedLogs logs = RecordedLogs.of(AggregateWriter.class)) {
                final TestAggregate aggregate = aggregate(childWriter(rows -> {
                    throw new OptimisticLockingFailureException("moved by another save");
                }));

                final SaveOutcome actual = write(aggregate, inserts());

                assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
                assertThat(logs.events())
                        .filteredOn(event -> event.getFormattedMessage().contains(parentId.toString()))
                        .extracting(ILoggingEvent::getLevel)
                        .containsExactly(Level.WARN);
            }
        }

        @Test
        void write_shouldDeliverFailed_whenTheExecutorRejects() throws Exception {
            final ExecutorService stopped = Executors.newSingleThreadExecutor();
            stopped.shutdown();

            final SaveOutcome actual =
                    write(writer(stopped), aggregate(new ChildWriter()), inserts(), CommitMode.PERIODIC);

            assertThat(actual)
                    .isInstanceOfSatisfying(
                            SaveOutcome.Failed.class,
                            failed -> assertThat(failed.cause()).isInstanceOf(RejectedExecutionException.class));
        }

        @Test
        void write_shouldCountRowsAndTime() throws Exception {
            final TestAggregate aggregate = aggregate(new ChildWriter());
            write(aggregate, inserts());
            write(aggregate, deletes());
            write(
                    aggregate(childWriter(rows -> {
                        throw new IllegalStateException("broken writer");
                    })),
                    inserts());

            assertThat(registry.get(AggregateWriter.ROWS)
                            .tags("aggregate", "test", "op", "upsert")
                            .counter()
                            .count())
                    .isEqualTo(2);
            assertThat(registry.get(AggregateWriter.ROWS)
                            .tags("aggregate", "test", "op", "delete")
                            .counter()
                            .count())
                    .isEqualTo(2);
            assertThat(registry.get(AggregateWriter.SAVE)
                            .tags("aggregate", "test", "outcome", "committed")
                            .timer()
                            .count())
                    .isEqualTo(2);
            assertThat(registry.get(AggregateWriter.SAVE)
                            .tags("aggregate", "test", "outcome", "failed")
                            .timer()
                            .count())
                    .isOne();
        }
    }

    @Nested
    class Reconcile {
        // The commit of a "late" row waits for this lock.
        private static final String GATE = "hashtextextended(CAST(? AS text), 0)";

        private final UUID rowId = EntityIds.next();

        private record LateRow(UUID id, int value) {}

        private record LateWriter(JdbcTemplate jdbc) implements PartWriter<LateRow> {
            @Override
            public List<LateRow> insert(List<LateRow> rows) {
                rows.forEach(row -> jdbc.update("INSERT INTO late (id, value) VALUES (?, ?)", row.id(), row.value()));
                return rows;
            }

            @Override
            public List<LateRow> update(List<LateRow> rows) {
                rows.forEach(row -> jdbc.update("UPDATE late SET value = ? WHERE id = ?", row.value(), row.id()));
                return rows;
            }

            @Override
            public void delete(Collection<LateRow> rows) {
                rows.forEach(row -> jdbc.update("DELETE FROM late WHERE id = ?", row.id()));
            }
        }

        private TestAggregate lateAggregate(JdbcTemplate jdbc) {
            return new TestAggregate(
                    rowId,
                    List.of(new AggregatePart<>(
                            "late", Map.of(), Map::<UUID, LateRow>of, new LateWriter(jdbc), held -> storedRows(jdbc))));
        }

        private Map<UUID, LateRow> storedRows(JdbcTemplate jdbc) {
            return jdbc
                    .query(
                            "SELECT value FROM late WHERE id = ?",
                            (row, _) -> new LateRow(rowId, row.getInt("value")),
                            rowId)
                    .stream()
                    .collect(Collectors.toMap(LateRow::id, Function.identity()));
        }

        private boolean isWaitedFor(long key) {
            return JDBC.queryForObject("""
                SELECT count(*) = 1 FROM pg_locks
                WHERE locktype = 'advisory' AND NOT granted AND ((classid::bigint << 32) | objid::bigint) = ?
                """, Boolean.class, key);
        }

        @ParameterizedTest(name = "stored before: {0}")
        @NullSource
        @ValueSource(ints = 1)
        void reconcile_shouldLeaveTheDatabaseAsMemory_whenTheFailedSaveCommitsLate(Integer stored) throws Exception {
            final Map<UUID, LateRow> memory = stored == null ? Map.of() : Map.of(rowId, new LateRow(rowId, stored));
            new LateWriter(JDBC).insert(List.copyOf(memory.values()));
            final CompletableFuture<SaveOutcome> next = new CompletableFuture<>();
            try (Connection holding = DATA_SOURCE.getConnection();
                    Connection impatient = DATA_SOURCE.getConnection()) {
                final JdbcTemplate gate = new JdbcTemplate(new SingleConnectionDataSource(holding, true));
                gate.queryForList("SELECT pg_advisory_lock(" + GATE + ")", rowId);
                impatient.setNetworkTimeout(Runnable::run, 1_000);
                final JdbcTemplate impatientJdbc = new JdbcTemplate(new SingleConnectionDataSource(impatient, true));
                final AggregateWriter losingTheAnswer = new AggregateWriter(
                        impatientJdbc,
                        new DataSourceTransactionManager(impatientJdbc.getDataSource()),
                        executor,
                        registry);

                assertThat(write(
                                losingTheAnswer,
                                lateAggregate(impatientJdbc),
                                List.of(RowChanges.of(memory, Map.of(rowId, new LateRow(rowId, 2)))),
                                CommitMode.SYNCHRONOUS))
                        .isInstanceOf(SaveOutcome.Failed.class);
                assertThat(isWaitedFor(JDBC.queryForObject("SELECT " + GATE, Long.class, rowId)))
                        .as("the lost commit still runs")
                        .isTrue();
                writer.reconcile(
                        lateAggregate(JDBC),
                        List.of(new AggregatePart.Frozen<>(Snapshot.of(memory), Set.of(), null)),
                        CommitMode.SYNCHRONOUS,
                        Runnable::run,
                        (actual, _) -> next.complete(actual));
                while (!next.isDone()
                        && !isWaitedFor(rowId.getMostSignificantBits() ^ rowId.getLeastSignificantBits())) {
                    Thread.sleep(10);
                }
                gate.queryForList("SELECT pg_advisory_unlock(" + GATE + ")", rowId);

                assertThat(next.get(10, TimeUnit.SECONDS)).isInstanceOf(SaveOutcome.Committed.class);
                // Granted only once the late commit is over.
                gate.queryForList("SELECT pg_advisory_xact_lock(" + GATE + ")", rowId);
                assertThat(storedRows(JDBC)).isEqualTo(memory);
            }
        }

        @Test
        void reconcile_shouldBuildTheRowsBeforeItsTransaction() throws Exception {
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            final List<Boolean> builtInTransaction = new ArrayList<>();
            final Map<UUID, ParentRow> rows = Map.of(parentId, new ParentRow(parentId));

            writer.reconcile(
                    aggregate(new ChildWriter()),
                    List.of(
                            new AggregatePart.Frozen<>(
                                    new Snapshot<UUID, ParentRow>() {
                                        @Override
                                        public Set<UUID> keys() {
                                            return rows.keySet();
                                        }

                                        @Override
                                        public Map<UUID, ParentRow> rows(Function<UUID, ParentRow> saved) {
                                            builtInTransaction.add(
                                                    TransactionSynchronizationManager.isActualTransactionActive());
                                            return rows;
                                        }
                                    },
                                    Set.of(),
                                    null),
                            new AggregatePart.Frozen<>(Snapshot.of(Map.of()), Set.of(), null)),
                    CommitMode.PERIODIC,
                    Runnable::run,
                    (actual, _) -> outcome.complete(actual));

            assertThat(outcome.get(10, TimeUnit.SECONDS)).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(builtInTransaction).containsExactly(false);
        }

        @Test
        void reconcile_shouldWriteTheDifferenceToTheRowsReadInItsTransaction() throws Exception {
            JDBC.update("INSERT INTO parent (id) VALUES (?)", parentId);
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            final List<RowChanges<?, ?>> written = new ArrayList<>();

            writer.reconcile(
                    aggregate(new ChildWriter()),
                    List.of(
                            new AggregatePart.Frozen<>(
                                    Snapshot.of(Map.of(parentId, new ParentRow(parentId))), Set.of(), null),
                            new AggregatePart.Frozen<>(
                                    Snapshot.of(Map.of(childId, new ChildRow(childId, parentId))), Set.of(), null)),
                    CommitMode.PERIODIC,
                    Runnable::run,
                    (actual, changes) -> {
                        written.addAll(changes);
                        outcome.complete(actual);
                    });

            assertThat(outcome.get(10, TimeUnit.SECONDS)).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("parent", parentId)).isOne();
            assertThat(rows("child", childId)).isOne();
            assertThat(readInTransaction).containsExactly(true, true);
            assertThat(written)
                    .containsExactly(
                            RowChanges.of(Map.of(), Map.of()),
                            RowChanges.of(Map.of(), Map.of(childId, new ChildRow(childId, parentId))));
        }
    }

    @Nested
    class Refused {
        // Its own parent, which a constraint forbids.
        private final ChildRow bad = new ChildRow(childId, childId);

        private record Repeated(SaveOutcome outcome, List<RowChanges<?, ?>> changes) {}

        private record Seat(UUID id, int number) {}

        private Repeated repeat(TestAggregate aggregate, List<Map<UUID, ?>> rows) throws Exception {
            final CompletableFuture<Repeated> outcome = new CompletableFuture<>();
            writer.reconcile(
                    aggregate,
                    rows.stream()
                            .<AggregatePart.Frozen<?, ?>>map(
                                    part -> new AggregatePart.Frozen<>(Snapshot.of(part), Set.of(), null))
                            .toList(),
                    CommitMode.PERIODIC,
                    Runnable::run,
                    (actual, changes) -> outcome.complete(new Repeated(actual, changes)));
            return outcome.get(10, TimeUnit.SECONDS);
        }

        private List<Map<UUID, ?>> family(ChildRow... children) {
            final Map<UUID, ChildRow> rows = new HashMap<>();
            for (ChildRow child : children) {
                rows.put(child.id(), child);
            }
            return List.of(Map.of(parentId, new ParentRow(parentId)), rows);
        }

        private double refused() {
            return registry.find(AggregateWriter.REFUSED).counters().stream()
                    .mapToDouble(Counter::count)
                    .sum();
        }

        @Test
        void refused_shouldFailTheFirstSave_whichMayFollowACommitWithALostAnswer() throws Exception {
            final SaveOutcome actual = write(
                    aggregate(new ChildWriter()),
                    List.of(
                            RowChanges.of(Map.of(), Map.of(parentId, new ParentRow(parentId))),
                            RowChanges.of(Map.of(), Map.of(childId, bad))));

            assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
            assertThat(refused()).isZero();
        }

        @Test
        void refused_shouldCostOnlyItself_whenTheSaveIsRepeated() throws Exception {
            final ChildRow good = new ChildRow(EntityIds.next(), parentId);

            final Repeated actual = repeat(aggregate(new ChildWriter()), family(bad, good));

            assertThat(actual.outcome()).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("parent", parentId)).isOne();
            assertThat(rows("child", good.id())).isOne();
            assertThat(rows("child", childId)).isZero();
            assertThat(actual.changes().getLast().inserts())
                    .as("memory takes the refused row for a saved one")
                    .isEqualTo(Map.of(childId, bad, good.id(), good));
            assertThat(registry.get(AggregateWriter.REFUSED)
                            .tags("table", "child", "constraint", "child_is_not_its_parent")
                            .counter()
                            .count())
                    .isOne();
            assertThat(actual.changes().getFirst().refused()).isTrue();
        }

        /** Its constraint speaks at the commit, when the database names no row; other rows may still swap their values. */
        @Test
        void refused_shouldCostOneRowOfADeferredConstraint() throws Exception {
            final UUID first = EntityIds.next();
            final UUID second = EntityIds.next();
            final Map<UUID, Seat> thrones = Map.of(first, new Seat(first, 1), second, new Seat(second, 2));
            final Map<UUID, Seat> swapped = Map.of(first, new Seat(first, 2), second, new Seat(second, 1));
            new SeatWriter("throne").insert(List.copyOf(thrones.values()));
            final TestAggregate aggregate = new TestAggregate(
                    EntityIds.next(),
                    List.of(
                            new AggregatePart<>(
                                    "seat", Map.of(), Map::<UUID, Seat>of, new SeatWriter("seat"), _ -> Map.of()),
                            new AggregatePart<>(
                                    "throne", thrones, () -> swapped, new SeatWriter("throne"), _ -> thrones)));

            final Repeated actual =
                    repeat(aggregate, List.of(Map.of(first, new Seat(first, 1), second, new Seat(second, 1)), swapped));

            assertThat(actual.outcome()).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("seat", first) + rows("seat", second)).isOne();
            assertThat(JDBC.queryForObject("SELECT number FROM throne WHERE id = ?", Integer.class, first))
                    .isEqualTo(2);
            assertThat(actual.changes()).anyMatch(RowChanges::refused);
        }

        private record SeatWriter(String table) implements PartWriter<Seat> {
            @Override
            public List<Seat> insert(List<Seat> rows) {
                rows.forEach(seat ->
                        JDBC.update("INSERT INTO " + table + " (id, number) VALUES (?, ?)", seat.id(), seat.number()));
                return rows;
            }

            @Override
            public List<Seat> update(List<Seat> rows) {
                rows.forEach(seat ->
                        JDBC.update("UPDATE " + table + " SET number = ? WHERE id = ?", seat.number(), seat.id()));
                return rows;
            }

            @Override
            public void delete(Collection<Seat> rows) {}
        }

        @ParameterizedTest(name = "a row in the database: {0}")
        @ValueSource(booleans = {true, false})
        void refused_shouldCostARowNobodyHoldsOnlyItsBadValue(boolean stored) throws Exception {
            final List<String> applied = new ArrayList<>();
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            JDBC.update("INSERT INTO parent (id) VALUES (?)", parentId);
            if (stored) {
                JDBC.update("INSERT INTO child (id, parent_id) VALUES (?, ?)", childId, parentId);
            }

            writer.writeLinked(
                    List.of(),
                    Map.of(
                            childId,
                            new UnheldRow.Refusable<>(
                                    bad,
                                    row -> {
                                        JDBC.update(
                                                "INSERT INTO child (id, parent_id) VALUES (?, ?)"
                                                        + " ON CONFLICT (id) DO UPDATE SET parent_id = excluded.parent_id",
                                                row.id(),
                                                row.parentId());
                                        return () -> applied.add("written");
                                    },
                                    () -> stored ? List.of(new ChildRow(childId, parentId)) : List.of(),
                                    () -> applied.add("given up"))),
                    true,
                    Runnable::run,
                    written -> {
                        written.unheld().forEach(Runnable::run);
                        outcome.complete(written.outcome());
                    });

            assertThat(outcome.get(10, TimeUnit.SECONDS)).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(rows("child", childId)).isEqualTo(stored ? 1 : 0);
            assertThat(applied).containsExactly(stored ? "written" : "given up");
        }

        @Test
        void refused_shouldNotCount_whenARepeatedSaveFailsForAnotherReason() throws Exception {
            final Repeated actual = repeat(
                    aggregate(childWriter(rows -> JDBC.execute("SELECT pg_terminate_backend(pg_backend_pid())"))),
                    family(new ChildRow(childId, parentId)));

            assertThat(actual.outcome()).isInstanceOf(SaveOutcome.Failed.class);
            assertThat(refused()).isZero();
        }
    }

    @Test
    void write_shouldOpenNoTransaction_whenTheComparisonFindsNothing() throws Exception {
        final CompletableFuture<List<RowChanges<?, ?>>> written = new CompletableFuture<>();
        final PlatformTransactionManager transactions = mock();
        final List<RowChanges<?, ?>> nothing =
                List.of(RowChanges.of(Map.of(), Map.of()), RowChanges.of(Map.of(), Map.of()));

        new AggregateWriter(JDBC, transactions, executor, registry)
                .write(
                        aggregate(new ChildWriter()),
                        nothing.stream()
                                .<PartDiff<?, ?>>map(changes -> PartDiff.later(() -> changes))
                                .toList(),
                        CommitMode.PERIODIC,
                        Runnable::run,
                        (_, changes) -> written.complete(changes));

        assertThat(written.get(10, TimeUnit.SECONDS)).isEqualTo(nothing);
        verifyNoInteractions(transactions);
    }

    @Nested
    class Close {
        // The save and the close start together; a varying spin moves one over the other.
        @Test
        void close_shouldRefuseTheSave_orLetItBeSeenInTheDatabase() throws Exception {
            final PlatformTransactionManager transactions = mock(withSettings().stubOnly());
            final JdbcTemplate jdbc = mock(withSettings().stubOnly());
            int refused = 0;
            int seen = 0;
            for (int i = 0; i < 5_000; i++) {
                final AggregateWriter closing = new AggregateWriter(jdbc, transactions, executor, registry);
                final UUID id = EntityIds.next();
                final CountDownLatch start = new CountDownLatch(1);
                final AtomicBoolean wrote = new AtomicBoolean();
                final CompletableFuture<Runnable> answer = new CompletableFuture<>();
                final AtomicReference<SaveOutcome> outcome = new AtomicReference<>();
                final UnheldRow.Write row = () -> {
                    wrote.set(true);
                    return () -> {};
                };
                final Map<UUID, UnheldRow.Write> rows = Map.of(id, row);
                executor.execute(() -> {
                    awaitStart(start);
                    closing.writeLinked(
                            List.of(), rows, false, answer::complete, written -> outcome.set(written.outcome()));
                });

                start.countDown();
                for (int spin = 0; spin < (i % 200) * 20; spin++) {
                    Thread.onSpinWait();
                }
                closing.close();
                final Set<UUID> inDatabase = closing.inDatabase();
                final Runnable answered = answer.get(10, TimeUnit.SECONDS);

                if (wrote.get()) {
                    seen++;
                    assertThat(inDatabase).as("round %d", i).containsExactly(id);
                } else {
                    refused++;
                }
                answered.run();
                assertThat(outcome.get() instanceof SaveOutcome.Committed).isEqualTo(wrote.get());
                assertThat(closing.inDatabase()).isEmpty();
            }

            assertThat(refused).as("rounds in which the close came first").isPositive();
            assertThat(seen).as("rounds in which the save came first").isPositive();
        }

        private static void awaitStart(CountDownLatch start) {
            try {
                start.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Nested
    class WriteLinked {
        private final UUID otherId = EntityIds.next();

        private List<AggregateWriter.Member> members() {
            final TestAggregate other = new TestAggregate(
                    otherId,
                    List.of(new AggregatePart<>(
                            "parent", Map.of(), Map::<UUID, ParentRow>of, new ParentWriter(), held -> Map.of())));
            return List.of(
                    AggregateWriter.Member.diffed(aggregate(new ChildWriter()), diffs(inserts())),
                    AggregateWriter.Member.diffed(
                            other, diffs(List.of(RowChanges.of(Map.of(), Map.of(otherId, new ParentRow(otherId)))))));
        }

        private SaveOutcome writeLinked(UnheldRow.Write unheld) throws Exception {
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            writer.writeLinked(
                    members(),
                    Map.of(EntityIds.next(), unheld),
                    false,
                    Runnable::run,
                    written -> outcome.complete(written.outcome()));
            return outcome.get(10, TimeUnit.SECONDS);
        }

        @Test
        void writeLinked_shouldRollBackEveryMember_whenAnUnheldRowFails() throws Exception {
            final SaveOutcome actual = writeLinked(() -> {
                throw new OptimisticLockingFailureException("moved by another save");
            });

            assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
            assertThat(rows("parent", parentId)).isZero();
            assertThat(rows("parent", otherId)).isZero();
        }

        @Test
        void writeLinked_shouldLockEveryMemberAndUnheldRow() throws Exception {
            final List<Integer> locks = new ArrayList<>();

            writeLinked(() -> {
                locks.add(JDBC.queryForObject(
                        "SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND pid = pg_backend_pid()",
                        Integer.class));
                return () -> {};
            });

            assertThat(locks).containsExactly(3);
        }

        @Test
        void writeLinked_shouldCommitEveryMemberAndUnheldRowSynchronously() throws Exception {
            final SaveOutcome actual = writeLinked(() -> {
                settings.add(JDBC.queryForObject("SHOW synchronous_commit", String.class));
                return () -> {};
            });

            assertThat(actual).isInstanceOf(SaveOutcome.Committed.class);
            assertThat(settings).containsExactly("on");
            assertThat(rows("parent", parentId)).isOne();
            assertThat(rows("child", childId)).isOne();
            assertThat(rows("parent", otherId)).isOne();
        }
    }
}
