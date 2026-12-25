/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter.MeterProvider;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes the row-changes of one save on the task executor, all parts in one transaction: a failure rolls back the
 * whole save and the saved-rows stay. A linked save writes several aggregates and unheld rows in that transaction.
 */
@Slf4j
public final class AggregateWriter {
    public static final String SAVE = "l2nx.persistence.save";
    public static final String ROWS = "l2nx.persistence.rows";
    public static final String REFUSED = "l2nx.persistence.refused";
    static final String AGGREGATE_TAG = "aggregate";
    static final String TABLE_TAG = "table";
    static final String CONSTRAINT_TAG = "constraint";
    private static final String NO_NAME = "none";
    private static final String LINKED_TYPE = "linked";

    private static final int MOST_MEMBERS_READ = 200;
    private static final int MOST_ROWS_READ = 10_000;
    // Bounds the wait on a still-running earlier transaction, which would otherwise pin a second connection.
    /** In a line of the log: a group may have thousands. */
    private static final int MOST_NAMED_MEMBERS = 10;

    private static final String SETTINGS = "SET LOCAL lock_timeout = '5s'";
    static final String PERIODIC_SETTINGS = SETTINGS + "; SET LOCAL synchronous_commit = off";
    private static final String LOCK = "SELECT pg_advisory_xact_lock(key) FROM unnest(?) AS key";
    private static final String OUTCOME_TAG = "outcome";
    private static final String OP_TAG = "op";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final Executor executor;
    private final MeterRegistry registry;
    private final MeterProvider<Timer> saves;
    private final MeterProvider<Counter> rows;
    // The world loop takes a save out after each answer, so no lock. Answers come nearly in order: it is found at the
    // head.
    private final Queue<Save> inDatabase = new ConcurrentLinkedQueue<>();

    private volatile boolean closed;
    /** Null while the database answers. */
    private final AtomicReference<Silence> silence = new AtomicReference<>();

    private final MeterProvider<Counter> refused;
    private final RefusedRows refusedRows;

    public AggregateWriter(
            JdbcTemplate jdbc, PlatformTransactionManager transactions, Executor executor, MeterRegistry registry) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(transactions);
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.executor = executor;
        this.registry = registry;
        this.saves = Timer.builder(SAVE)
                .description("Write-behind save transactions of aggregates")
                .withRegistry(registry);
        this.rows = Counter.builder(ROWS)
                .description("Rows written by committed write-behind saves")
                .withRegistry(registry);
        this.refused = Counter.builder(REFUSED)
                .description("Repeated write-behind saves the database refused for a value in them")
                .withRegistry(registry);
        this.refusedRows = new RefusedRows(jdbc);
    }

    /**
     * One diff per part in the order of {@link Aggregate#parts()}; the outcome is delivered on {@code resultLoop} with the
     * changes as written, empty when the save failed.
     */
    void write(
            Aggregate aggregate,
            List<PartDiff<?, ?>> changes,
            CommitMode mode,
            Executor resultLoop,
            BiConsumer<SaveOutcome, List<RowChanges<?, ?>>> onOutcome) {
        submit(Member.diffed(aggregate, changes), false, mode, resultLoop, onOutcome);
    }

    /**
     * Writes the current rows of each part, frozen on the loop, against the rows its reader finds in the database
     * inside the write's own transaction: the saved-rows may lag a commit whose answer was lost.
     */
    public void reconcile(
            Aggregate aggregate,
            List<AggregatePart.Frozen<?, ?>> current,
            CommitMode mode,
            Executor resultLoop,
            BiConsumer<SaveOutcome, List<RowChanges<?, ?>>> onOutcome) {
        submit(Member.reconciled(aggregate, current), true, mode, resultLoop, onOutcome);
    }

    /**
     * Writes the aggregates and unheld rows a move linked in one transaction with synchronous commit: a crash never
     * keeps one end of the move without the other. The outcome is empty when the save failed.
     *
     * @param repeated whether these rows failed together before
     */
    void writeLinked(
            List<Member> members,
            Map<UUID, UnheldRow.Write> unheld,
            boolean repeated,
            Executor resultLoop,
            Consumer<Written> onOutcome) {
        submit(
                Save.builder()
                        .type(LINKED_TYPE)
                        .members(members)
                        .unheld(unheld)
                        .repeated(repeated)
                        .mode(CommitMode.SYNCHRONOUS)
                        .build(),
                resultLoop,
                onOutcome);
    }

    private void submit(
            Member member,
            boolean repeated,
            CommitMode mode,
            Executor resultLoop,
            BiConsumer<SaveOutcome, List<RowChanges<?, ?>>> onOutcome) {
        final Save save = Save.builder()
                .type(member.type())
                .members(List.of(member))
                .unheld(Map.of())
                .repeated(repeated)
                .mode(mode)
                .build();
        submit(
                save,
                resultLoop,
                written -> onOutcome.accept(
                        written.outcome(),
                        written.changes().isEmpty()
                                ? List.of()
                                : written.changes().getFirst()));
    }

    private void submit(Save save, Executor resultLoop, Consumer<Written> onOutcome) {
        try {
            executor.execute(() -> {
                final Timer.Sample sample = Timer.start(registry);
                complete(save, sample, run(save), resultLoop, onOutcome);
            });
        } catch (RejectedExecutionException e) {
            log.error("Save of {} not started: the executor is full or stopped", save.describe(), e);
            complete(save, Timer.start(registry), Written.failed(e), resultLoop, onOutcome);
        }
    }

    /** No save begins any more: one without a transaction fails without a word in the log. The open ones go on. */
    void close() {
        closed = true;
    }

    /**
     * Whom the open transactions write, and those that ended without the loop knowing it yet. After {@link #close()} no
     * save that still writes is missing.
     */
    Set<UUID> inDatabase() {
        return inDatabase.stream()
                .flatMap(
                        save -> Stream.concat(save.members().stream().map(Member::id), save.unheld().keySet().stream()))
                .collect(Collectors.toSet());
    }

    private Written transaction(Save save, TransactionCallback<Written> work) {
        return transactions.execute(status -> {
            // In this order: who does not see the close here is seen by whoever asks after it.
            inDatabase.add(save);
            if (closed) {
                remove(save);
                throw new WriterClosedException();
            }
            return work.doInTransaction(status);
        });
    }

    // By instance: equal records would be compared field by field.
    private void remove(Save save) {
        for (Iterator<Save> open = inDatabase.iterator(); open.hasNext(); ) {
            if (open.next() == save) {
                open.remove();
                return;
            }
        }
    }

    /** The save was not tried, so its rows are as they were. */
    abstract static sealed class NotTriedException extends RuntimeException {
        private NotTriedException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static final class WriterClosedException extends NotTriedException {
        private WriterClosedException() {
            super("The server stops and waits for no more saves", null);
        }
    }

    static final class DatabaseAwayException extends NotTriedException {
        /** @param reason how the save ended that has found out */
        private DatabaseAwayException(Throwable reason) {
            super("The database does not answer", reason);
        }
    }

    /**
     * @param cause what the first save heard that lost its connection
     * @param asked whether a question had no answer either
     */
    private record Silence(long sinceNanos, Throwable cause, boolean asked) {
        private Silence afterTheQuestion() {
            return new Silence(sinceNanos, cause, true);
        }
    }

    /** Of a save that is not tried while the database is away. */
    DatabaseAwayException databaseAway() {
        final Silence current = silence.get();
        // It may have come back just now.
        return new DatabaseAwayException(current == null ? null : current.cause());
    }

    /** Since a save has lost its connection or got none. Until {@link #askForTheDatabase} has an answer no save is tried. */
    boolean isDatabaseAway() {
        return silence.get() != null;
    }

    /** It has not answered a question either. Often a single connection was lost, and the question is answered within milliseconds. */
    public boolean isDatabaseKnownToBeAway() {
        final Silence current = silence.get();
        return current != null && current.asked();
    }

    /** @param asked on {@code resultLoop}, whatever the answer was */
    void askForTheDatabase(Executor resultLoop, Runnable asked) {
        final Runnable question = () -> {
            try {
                jdbc.execute("SELECT 1");
                final long away = System.nanoTime() - silence.getAndSet(null).sinceNanos();
                log.info("The database answers again after {} s", TimeUnit.NANOSECONDS.toSeconds(away));
            } catch (RuntimeException | Error e) {
                silence.updateAndGet(Silence::afterTheQuestion);
                log.debug("The database does not answer yet", e);
            }
            resultLoop.execute(asked);
        };
        try {
            executor.execute(question);
        } catch (RejectedExecutionException e) {
            log.error("Nobody asks for the database any more: the executor is stopped", e);
        }
    }

    // Of all threads that wait for an answer the first one says so.
    private void databaseWentAway(Throwable failure) {
        if (silence.compareAndSet(null, new Silence(System.nanoTime(), failure, false))) {
            log.error("The database does not answer. The game goes on, and nothing is saved until it does", failure);
        }
    }

    private static boolean isConnectionLost(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            // The pool closes a broken connection, so the rollback fails as well, and what broke it stands beside that.
            if (cause instanceof TransactionSystemException rollback
                    && rollback.getApplicationException() != null
                    && isConnectionLost(rollback.getApplicationException())) {
                return true;
            }
            // The pool has none to give.
            if (cause instanceof SQLTransientConnectionException) {
                return true;
            }
            // Connection exception, and the server says that it goes down or comes up.
            if (cause instanceof SQLException sql
                    && sql.getSQLState() != null
                    && (sql.getSQLState().startsWith("08") || sql.getSQLState().startsWith("57P"))) {
                return true;
            }
        }
        return false;
    }

    // An Error is caught too: escaping on the executor it would leave the aggregates in flight for good.
    private Written run(Save save) {
        // Not even a connection is asked for: with the database away each would wait for one.
        if (closed) {
            return Written.failed(new WriterClosedException());
        }
        if (isDatabaseAway()) {
            return Written.failed(databaseAway());
        }
        final Written written;
        try {
            prepare(save);
            if (save.isEmpty()) {
                return save.written();
            }
            written = transaction(save, status -> {
                begin(save);
                final List<List<RowChanges<?, ?>>> changes =
                        save.repeated() ? writeRepeated(save.members()) : writeOneByOne(save.members());
                final List<Runnable> committed = new ArrayList<>(save.unheld().size());
                for (UnheldRow.Write row : save.unheld().values()) {
                    committed.add(row.write());
                }
                return new Written(new SaveOutcome.Committed(), changes, committed);
            });
            settle(save, written);
        } catch (WriterClosedException e) {
            return Written.failed(e);
        } catch (OptimisticLockingFailureException e) {
            log.warn("Save of {} lost a row to another save and was rolled back", save.describe(), e);
            return Written.failed(e);
        } catch (RuntimeException | Error e) {
            final ServerErrorMessage refusal = save.repeated() ? RefusedRows.refusalOf(e) : null;
            if (refusal != null) {
                refused.withTags(TABLE_TAG, orNone(refusal.getTable()), CONSTRAINT_TAG, orNone(refusal.getConstraint()))
                        .increment();
                // Rolled back for certain, and the second try puts it in again.
                remove(save);
                return writeWithoutRefused(save);
            }
            log.error("Save of {} failed and was rolled back", save.describe(), e);
            if (isConnectionLost(e)) {
                databaseWentAway(e);
            }
            return Written.failed(e);
        }
        count(save, written);
        return written;
    }

    private void begin(Save save) {
        jdbc.execute(save.mode() == CommitMode.PERIODIC ? PERIODIC_SETTINGS : SETTINGS);
        // Waits out a commit whose answer was lost; a separate statement, so the reads after it see those rows.
        jdbc.queryForList(LOCK, (Object) save.lockKeys());
    }

    private Written writeWithoutRefused(Save save) {
        try {
            final Written written = transaction(save, status -> {
                begin(save);
                return refusedRows.write(status, save);
            });
            settle(save, written);
            count(save, written);
            return written;
        } catch (WriterClosedException e) {
            return Written.failed(e);
        } catch (RuntimeException | Error e) {
            log.error("Save of {} without the values the database refuses failed too", save.describe(), e);
            return Written.failed(e);
        }
    }

    // Before the transaction, which would hold its locks and its connection meanwhile.
    private static void prepare(Save save) {
        for (Member member : save.members()) {
            if (member.frozen() == null) {
                member.diffs().forEach(PartDiff::changes);
            } else {
                member.frozen().forEach(AggregatePart.Frozen::rows);
            }
        }
    }

    // The loop then takes the saved-rows as they are. Failing here is like an answer that was lost: the save is
    // repeated.
    private static void settle(Save save, Written written) {
        for (int i = 0; i < save.members().size(); i++) {
            final List<AggregatePart.Frozen<?, ?>> frozen =
                    save.members().get(i).frozen();
            if (frozen != null) {
                for (int part = 0; part < frozen.size(); part++) {
                    settle(frozen.get(part), written.changes().get(i).get(part));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <K, R> void settle(AggregatePart.Frozen<K, R> frozen, RowChanges<?, ?> written) {
        frozen.settle((RowChanges<K, R>) written);
    }

    private void count(Save save, Written written) {
        for (int i = 0; i < save.members().size(); i++) {
            count(save.members().get(i).type(), written.changes().get(i));
        }
    }

    // A value of a wrong form belongs to no constraint, and a tag must have a value.
    private static String orNone(String name) {
        return name == null ? NO_NAME : name;
    }

    private static List<List<RowChanges<?, ?>>> writeOneByOne(List<Member> members) {
        final List<List<RowChanges<?, ?>>> written = new ArrayList<>(members.size());
        for (Member member : members) {
            final List<RowChanges<?, ?>> changes = member.changes();
            written.add(upsert(member, changes));
            delete(member, changes);
        }
        return written;
    }

    /**
     * All members are compared before anything is written: until the commit only the holders of their locks change these
     * rows. They are deleted last of all, for the row of an item takes others along, which another member may be about to
     * update.
     */
    private static List<List<RowChanges<?, ?>>> writeRepeated(List<Member> members) {
        final List<List<RowChanges<?, ?>>> changes = new ArrayList<>(members.size());
        for (int from = 0; from < members.size(); ) {
            final int until = endOfRead(members, from);
            final StoredRows stored = StoredRows.read(members.subList(from, until));
            members.subList(from, until).forEach(member -> changes.add(member.changesAgainst(stored)));
            from = until;
        }
        final List<List<RowChanges<?, ?>>> written = new ArrayList<>(members.size());
        for (int i = 0; i < members.size(); i++) {
            written.add(upsert(members.get(i), changes.get(i)));
        }
        for (int i = 0; i < members.size(); i++) {
            delete(members.get(i), changes.get(i));
        }
        return written;
    }

    /** A statement takes so many parameters only, and the rows of thousands of members do not have to be in memory twice. */
    private static int endOfRead(List<Member> members, int from) {
        int rows = 0;
        int until = from;
        while ((until < members.size()) && (until - from < MOST_MEMBERS_READ) && (rows < MOST_ROWS_READ)) {
            rows += members.get(until).frozen().stream()
                    .mapToInt(part -> part.rows().size())
                    .sum();
            until++;
        }
        return until;
    }

    private static List<RowChanges<?, ?>> upsert(Member member, List<RowChanges<?, ?>> changes) {
        final List<RowChanges<?, ?>> upserted = new ArrayList<>(changes.size());
        for (int i = 0; i < member.parts().size(); i++) {
            upserted.add(upsert(member.parts().get(i), changes.get(i)));
        }
        return upserted;
    }

    private static void delete(Member member, List<RowChanges<?, ?>> changes) {
        for (int i = member.parts().size() - 1; i >= 0; i--) {
            delete(member.parts().get(i), changes.get(i));
        }
    }

    private void count(String type, List<RowChanges<?, ?>> written) {
        int upserts = 0;
        int deletes = 0;
        for (RowChanges<?, ?> part : written) {
            upserts += part.inserts().size() + part.updates().size();
            deletes += part.deletes().size();
        }
        rows.withTags(AGGREGATE_TAG, type, OP_TAG, "upsert").increment(upserts);
        rows.withTags(AGGREGATE_TAG, type, OP_TAG, "delete").increment(deletes);
    }

    private void complete(
            Save save, Timer.Sample sample, Written written, Executor resultLoop, Consumer<Written> onOutcome) {
        sample.stop(saves.withTags(AGGREGATE_TAG, save.type(), OUTCOME_TAG, outcomeTag(written.outcome())));
        try {
            resultLoop.execute(() -> {
                remove(save);
                onOutcome.accept(written);
            });
        } catch (RejectedExecutionException e) {
            log.warn("Outcome of the save of {} not delivered: the loop has stopped", save.describe(), e);
        }
    }

    private static String outcomeTag(SaveOutcome outcome) {
        return switch (outcome) {
            case SaveOutcome.Committed committed -> "committed";
            case SaveOutcome.Failed failed -> "failed";
        };
    }

    // The changes at a part's index are that part's own changes(), so their types are the part's.
    @SuppressWarnings("unchecked")
    private static <K, R> RowChanges<K, R> upsert(AggregatePart<K, R> part, RowChanges<?, ?> changes) {
        return part.upsert((RowChanges<K, R>) changes);
    }

    @SuppressWarnings("unchecked")
    private static <K, R> RowChanges<K, R> changesAgainstDatabase(
            AggregatePart<K, R> part, AggregatePart.Frozen<?, ?> current) {
        return part.changesAgainstDatabase((AggregatePart.Frozen<K, R>) current);
    }

    @SuppressWarnings("unchecked")
    private static <K, R> void delete(AggregatePart<K, R> part, RowChanges<?, ?> changes) {
        part.delete((RowChanges<K, R>) changes);
    }

    /**
     * One aggregate of a save, taken on the loop so the executor reads nothing of the aggregate itself.
     *
     * @param diffs of each part, {@code null} for one that is compared with the database
     * @param frozen of each part, {@code null} for one that is compared with its saved-rows
     */
    @Builder(toBuilder = true)
    record Member(
            UUID id,
            String type,
            List<AggregatePart<?, ?>> parts,
            List<PartDiff<?, ?>> diffs,
            List<AggregatePart.Frozen<?, ?>> frozen) {
        static Member diffed(Aggregate aggregate, List<PartDiff<?, ?>> diffs) {
            return of(aggregate).diffs(diffs).build();
        }

        /** @param current the rows of each part, diffed against the database inside the transaction */
        static Member reconciled(Aggregate aggregate, List<AggregatePart.Frozen<?, ?>> current) {
            return of(aggregate).frozen(current).build();
        }

        private static MemberBuilder of(Aggregate aggregate) {
            return Member.builder().id(aggregate.id()).type(aggregate.type()).parts(aggregate.parts());
        }

        /** Inside the transaction, of a member that is compared with the database. */
        List<RowChanges<?, ?>> changesAgainst(StoredRows stored) {
            final List<RowChanges<?, ?>> changes = new ArrayList<>(parts.size());
            for (int i = 0; i < parts.size(); i++) {
                changes.add(changesAgainst(stored, parts.get(i), frozen.get(i)));
            }
            return changes;
        }

        // The frozen part at a part's index is that part's own.
        @SuppressWarnings("unchecked")
        private static <K, R> RowChanges<K, R> changesAgainst(
                StoredRows stored, AggregatePart<K, R> part, AggregatePart.Frozen<?, ?> frozen) {
            final AggregatePart.Frozen<K, R> own = (AggregatePart.Frozen<K, R>) frozen;
            return part.changesAgainst(stored.of(part, own), own);
        }

        /** Inside the transaction. */
        List<RowChanges<?, ?>> changes() {
            final List<RowChanges<?, ?>> changes = new ArrayList<>(parts.size());
            for (int i = 0; i < parts.size(); i++) {
                changes.add(
                        frozen == null ? diffs.get(i).changes() : changesAgainstDatabase(parts.get(i), frozen.get(i)));
            }
            return changes;
        }
    }

    /** @param type the {@code aggregate} tag of the save meter: the member's type, or {@code linked} */
    @Builder(toBuilder = true)
    record Save(
            String type, List<Member> members, Map<UUID, UnheldRow.Write> unheld, boolean repeated, CommitMode mode) {
        // Sorted, so two saves that share several keys cannot deadlock.
        private Long[] lockKeys() {
            return Stream.concat(members.stream().map(Member::id), unheld.keySet().stream())
                    .map(id -> id.getMostSignificantBits() ^ id.getLeastSignificantBits())
                    .sorted()
                    .toArray(Long[]::new);
        }

        /** Whether the comparison with the saved-rows found nothing to write. */
        private boolean isEmpty() {
            return unheld.isEmpty()
                    && members.stream()
                            .allMatch(member -> (member.frozen() == null)
                                    && member.diffs().stream()
                                            .allMatch(diff -> diff.changes().isEmpty()));
        }

        /** What an empty save has written. */
        private Written written() {
            return new Written(
                    new SaveOutcome.Committed(),
                    members.stream().map(Member::changes).toList(),
                    List.of());
        }

        private String describe() {
            final String named = this.members.stream()
                    .limit(MOST_NAMED_MEMBERS)
                    .map(member -> member.type() + " " + member.id())
                    .collect(Collectors.joining(", "));
            final int others = this.members.size() - MOST_NAMED_MEMBERS;
            final String members = others > 0 ? named + " and " + others + " more" : named;
            if (unheld.isEmpty()) {
                return members;
            }
            return this.members.isEmpty()
                    ? unheld.size() + " unheld rows"
                    : members + " with " + unheld.size() + " unheld rows";
        }
    }

    /**
     * @param changes per member, in the order of the save
     * @param unheld what the loop applies for each unheld row once the save committed
     */
    @Builder(toBuilder = true)
    record Written(SaveOutcome outcome, List<List<RowChanges<?, ?>>> changes, List<Runnable> unheld) {
        static Written failed(Throwable cause) {
            return new Written(new SaveOutcome.Failed(cause), List.of(), List.of());
        }
    }
}
