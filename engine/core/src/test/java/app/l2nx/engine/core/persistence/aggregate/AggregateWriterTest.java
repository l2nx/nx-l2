/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.identity.EntityIds;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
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
            CREATE TABLE child (id uuid PRIMARY KEY, parent_id uuid NOT NULL REFERENCES parent ON DELETE RESTRICT)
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
        target.write(aggregate, changes, mode, Runnable::run, (actual, written) -> outcome.complete(actual));
        return outcome.get(10, TimeUnit.SECONDS);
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
        void write_shouldDeliverFailedAndWarn_whenAnOptimisticLockFails() throws Exception {
            final Logger writerLog = (Logger) LoggerFactory.getLogger(AggregateWriter.class);
            final ListAppender<ILoggingEvent> logs = new ListAppender<>();
            logs.start();
            writerLog.addAppender(logs);
            try {
                final TestAggregate aggregate = aggregate(childWriter(rows -> {
                    throw new OptimisticLockingFailureException("moved by another save");
                }));

                final SaveOutcome actual = write(aggregate, inserts());

                assertThat(actual).isInstanceOf(SaveOutcome.Failed.class);
                assertThat(logs.list)
                        .filteredOn(event -> event.getFormattedMessage().contains(parentId.toString()))
                        .extracting(ILoggingEvent::getLevel)
                        .containsExactly(Level.WARN);
            } finally {
                writerLog.detachAppender(logs);
                logs.stop();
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
        @Test
        void reconcile_shouldWriteTheDifferenceToTheRowsReadInItsTransaction() throws Exception {
            JDBC.update("INSERT INTO parent (id) VALUES (?)", parentId);
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            final List<RowChanges<?, ?>> written = new ArrayList<>();

            writer.reconcile(
                    aggregate(new ChildWriter()),
                    List.of(
                            new AggregatePart.Frozen<>(Map.of(parentId, new ParentRow(parentId)), Set.of()),
                            new AggregatePart.Frozen<>(Map.of(childId, new ChildRow(childId, parentId)), Set.of())),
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
    class WriteLinked {
        private final UUID otherId = EntityIds.next();

        private List<AggregateWriter.Member> members() {
            final TestAggregate other = new TestAggregate(
                    otherId,
                    List.of(new AggregatePart<>(
                            "parent", Map.of(), Map::<UUID, ParentRow>of, new ParentWriter(), held -> Map.of())));
            return List.of(
                    AggregateWriter.Member.diffed(aggregate(new ChildWriter()), inserts()),
                    AggregateWriter.Member.diffed(
                            other, List.of(RowChanges.of(Map.of(), Map.of(otherId, new ParentRow(otherId))))));
        }

        private SaveOutcome writeLinked(UnheldRow.Write unheld) throws Exception {
            final CompletableFuture<SaveOutcome> outcome = new CompletableFuture<>();
            writer.writeLinked(
                    members(), List.of(unheld), Runnable::run, written -> outcome.complete(written.outcome()));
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
