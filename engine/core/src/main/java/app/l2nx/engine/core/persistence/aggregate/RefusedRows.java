/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.util.function.SingletonSupplier;

/**
 * Writes a save the database refuses for a value in it, row by row, so that a refused value costs only itself: with the
 * whole save refused for ever, nobody who traded with its character would be saved any more. All other values are
 * written, so the database never holds more of an item or of what it was paid with than memory. The next save of the
 * aggregate compares with the database and tries the refused ones again.
 */
@Slf4j
@RequiredArgsConstructor
final class RefusedRows {
    private final JdbcTemplate jdbc;

    /** @param values what the database does not have of the row */
    private record Refusal(UUID owner, String table, Object key, String constraint, String values) {}

    /** What the database says when it takes the connection but not the data: SQLState class 22 or 23, else {@code null}. */
    static ServerErrorMessage refusalOf(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException refusal) {
                final String state = refusal.getSQLState();
                return (state != null) && (state.startsWith("22") || state.startsWith("23"))
                        ? refusal.getServerErrorMessage()
                        : null;
            }
        }
        return null;
    }

    /** Inside the transaction of the save. */
    AggregateWriter.Written write(TransactionStatus status, AggregateWriter.Save save) {
        final Object start = status.createSavepoint();
        final Set<String> immediate = new LinkedHashSet<>();
        while (true) {
            final Pass pass = new Pass(status);
            final AggregateWriter.Written written = pass.write(save);
            final RuntimeException deferred = pass.attempt(() -> {
                        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
                        return null;
                    })
                    .refusal();
            if (deferred == null) {
                if (!pass.refusals.isEmpty()) {
                    log.error(
                            "The database refuses values; all else is saved, and these are tried again: {}",
                            pass.refusals);
                }
                return written;
            }
            // Checked with each row, the constraint names the row it refuses. The others stay deferred: rows that swap
            // a
            // unique value are right only together.
            final ServerErrorMessage refusal = refusalOf(deferred);
            if (!immediate.add("\"%s\".\"%s\"".formatted(refusal.getSchema(), refusal.getConstraint()))) {
                throw deferred;
            }
            status.rollbackToSavepoint(start);
            jdbc.execute("SET CONSTRAINTS " + String.join(", ", immediate) + " IMMEDIATE");
        }
    }

    private record Attempt<T>(T value, RuntimeException refusal) {}

    @RequiredArgsConstructor
    private static final class Pass {
        private final TransactionStatus status;
        private final List<Refusal> refusals = new ArrayList<>();
        private UUID owner;

        private <T> Attempt<T> attempt(Supplier<T> write) {
            final Object savepoint = status.createSavepoint();
            try {
                final T written = write.get();
                status.releaseSavepoint(savepoint);
                return new Attempt<>(written, null);
            } catch (RuntimeException e) {
                if (refusalOf(e) == null) {
                    throw e;
                }
                rollBack(savepoint);
                return new Attempt<>(null, e);
            }
        }

        /** Whether the database would take it; nothing is written. */
        private boolean takes(Runnable write) {
            final Object savepoint = status.createSavepoint();
            final boolean taken = attempt(() -> {
                                write.run();
                                return null;
                            })
                            .refusal()
                    == null;
            rollBack(savepoint);
            return taken;
        }

        private void rollBack(Object savepoint) {
            status.rollbackToSavepoint(savepoint);
            status.releaseSavepoint(savepoint);
        }

        private AggregateWriter.Written write(AggregateWriter.Save save) {
            final List<List<RowChanges<?, ?>>> changes =
                    new ArrayList<>(save.members().size());
            for (AggregateWriter.Member member : save.members()) {
                owner = member.id();
                changes.add(write(member));
            }
            final List<Runnable> unheld = new ArrayList<>(save.unheld().size());
            save.unheld().forEach((id, write) -> {
                owner = id;
                unheld.add(write(write));
            });
            return new AggregateWriter.Written(new SaveOutcome.Committed(), changes, unheld);
        }

        private List<RowChanges<?, ?>> write(AggregateWriter.Member member) {
            final List<AggregatePart<?, ?>> parts = member.parts();
            final List<RowChanges<?, ?>> changes = member.changes().apply(parts);
            final List<RowChanges<?, ?>> written = new ArrayList<>(parts.size());
            final int before = refusals.size();
            for (int i = 0; i < parts.size(); i++) {
                written.add(upsert(parts.get(i), changes.get(i)));
            }
            for (int i = parts.size() - 1; i >= 0; i--) {
                delete(parts.get(i), changes.get(i));
            }
            if (refusals.size() > before) {
                written.set(0, written.getFirst().toBuilder().refused(true).build());
            }
            return written;
        }

        // The changes at a part's index are that part's own changes(), so their types are the part's.
        @SuppressWarnings("unchecked")
        private <K, R> RowChanges<K, R> upsert(AggregatePart<K, R> part, RowChanges<?, ?> changes) {
            final RowChanges<K, R> own = (RowChanges<K, R>) changes;
            final Set<K> keys = new HashSet<>(own.inserts().keySet());
            keys.addAll(own.updates().keySet());
            final Supplier<Map<K, R>> stored = SingletonSupplier.of(() -> part.stored(keys));
            final Map<K, R> inserts = new HashMap<>();
            own.inserts().forEach((key, row) -> inserts.put(key, write(part, key, row, true, stored)));
            final Map<K, R> updates = new HashMap<>();
            own.updates().forEach((key, row) -> updates.put(key, write(part, key, row, false, stored)));
            return own.toBuilder().inserts(inserts).updates(updates).build();
        }

        @SuppressWarnings("unchecked")
        private <K, R> void delete(AggregatePart<K, R> part, RowChanges<?, ?> changes) {
            ((RowChanges<K, R>) changes).deletes().forEach((key, row) -> {
                final RuntimeException refusal = attempt(() -> {
                            part.writer().delete(List.of(row));
                            return null;
                        })
                        .refusal();
                if (refusal != null) {
                    refuse(part.table(), key, row.toString(), refusal);
                }
            });
        }

        /** @return the row of memory, under the version the database has it with, whatever was written of it */
        private <K, R> R write(AggregatePart<K, R> part, K key, R row, boolean insert, Supplier<Map<K, R>> storedRows) {
            final Attempt<R> whole = attempt(() -> write(part, row, insert));
            if (whole.refusal() == null) {
                return whole.value();
            }

            final MovableRows<K, R> movable = part.movable();
            final R stored = storedRows.get().get(key);
            if ((movable != null) && movable.isGone(row)) {
                if (stored != null) {
                    part.writer().delete(List.of(stored));
                }
                refuse(part.table(), key, row.toString(), whole.refusal());
                return movable.rebase(row, null);
            }
            final R memory = movable == null ? row : movable.rebase(row, stored);
            final R lesser = LesserRow.of(
                    memory,
                    bases(movable, memory, stored),
                    candidate -> takes(() -> write(part, candidate, stored == null)));
            if (!memory.equals(lesser)) {
                refuse(part.table(), key, LesserRow.missing(memory, lesser), whole.refusal());
            }
            if (lesser == null) {
                return memory;
            }
            final R written = write(part, lesser, stored == null);
            return movable == null ? row : movable.rebase(row, written);
        }

        // Only what moves between aggregates is worth a new row that lacks a value.
        private static <R> List<R> bases(MovableRows<?, R> movable, R memory, R stored) {
            if (movable != null) {
                return movable.bases(memory, stored);
            }
            return stored == null ? List.of() : List.of(stored);
        }

        private static <R> R write(AggregatePart<?, R> part, R row, boolean insert) {
            final List<R> rows = Collections.singletonList(row);
            return (insert ? part.writer().insert(rows) : part.writer().update(rows)).getFirst();
        }

        private Runnable write(UnheldRow.Write write) {
            final Attempt<Runnable> whole = attempt(write::write);
            if (whole.refusal() == null) {
                return whole.value();
            }
            if (write instanceof UnheldRow.Refusable<?> refusable) {
                return write(refusable, whole.refusal());
            }
            refuse("no holder", owner, write.toString(), whole.refusal());
            return () -> {};
        }

        private <R> Runnable write(UnheldRow.Refusable<R> write, RuntimeException refusal) {
            final R lesser = LesserRow.of(
                    write.row(),
                    write.bases().get(),
                    candidate -> takes(() -> write.with().apply(candidate)));
            if (!write.row().equals(lesser)) {
                refuse("no holder", owner, LesserRow.missing(write.row(), lesser), refusal);
            }
            return lesser == null ? write.givenUp() : write.with().apply(lesser);
        }

        private void refuse(String table, Object key, String values, RuntimeException cause) {
            refusals.add(new Refusal(owner, table, key, refusalOf(cause).getConstraint(), values));
        }
    }
}
