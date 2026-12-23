/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * One table of an aggregate: its saved-rows, the last committed copy, against the current rows of memory. Used only on
 * the owning loop, except {@link #changesAgainstDatabase}, {@link #upsert} and {@link #delete}, run by the writer.
 */
public final class AggregatePart<K, R> {
    private final String table;
    // Lent to the writer while a save runs: the loop changes them in place only when it takes the answer.
    private Map<K, R> saved;
    private final Supplier<? extends Snapshot<K, R>> snapshot;
    private final PartWriter<R> writer;
    private final PartReader<K, R> reader;
    private final MovableRows<K, R> movable;
    private final Supplier<?> state;
    private Object committedState;

    /**
     * A part whose rows never leave the aggregate: a key that leaves memory is deleted.
     *
     * @param reader the rows of this part in the database, diffed instead of the saved-rows after a failed save
     */
    public AggregatePart(
            String table,
            Map<K, R> loaded,
            Supplier<Map<K, R>> current,
            PartWriter<R> writer,
            PartReader<K, R> reader) {
        this(table, loaded, () -> Snapshot.of(Map.copyOf(current.get())), writer, reader, null, () -> null);
    }

    /**
     * A part whose rows move between aggregates: a key that leaves memory is deleted only when it was destroyed.
     *
     * @param state see {@link #keyed(String, Collection, Supplier, Function, PartWriter, Supplier, Supplier)}
     */
    public AggregatePart(
            String table,
            Map<K, R> loaded,
            Supplier<? extends Snapshot<K, R>> snapshot,
            PartWriter<R> writer,
            PartReader<K, R> reader,
            MovableRows<K, R> movable,
            Supplier<?> state) {
        this.table = table;
        this.saved = new HashMap<>(loaded);
        this.snapshot = snapshot;
        this.writer = writer;
        this.reader = reader;
        this.movable = movable;
        this.state = state;
    }

    /**
     * A part whose rows never leave the aggregate, indexed by {@code key}.
     *
     * @param stored the rows of this part in the database, read instead of the saved-rows after a failed save
     */
    public static <K, R> AggregatePart<K, R> keyed(
            String table,
            Collection<R> loaded,
            Supplier<? extends Collection<R>> current,
            Function<R, K> key,
            PartWriter<R> writer,
            Supplier<? extends Collection<R>> stored) {
        return keyed(table, loaded, current, key, writer, stored, () -> null);
    }

    /**
     * @param state an immutable value replaced whole by every change of the rows: while it is the instance of the last
     *     commit, no row is built. Gives {@code null} for a part that has none
     */
    public static <K, R> AggregatePart<K, R> keyed(
            String table,
            Collection<R> loaded,
            Supplier<? extends Collection<R>> current,
            Function<R, K> key,
            PartWriter<R> writer,
            Supplier<? extends Collection<R>> stored,
            Supplier<?> state) {
        return new AggregatePart<>(
                table,
                Snapshot.index(loaded, key),
                () -> Snapshot.of(Snapshot.index(current.get(), key)),
                writer,
                held -> Snapshot.index(stored.get(), key),
                null,
                state);
    }

    /** Of a table whose rows a save after a failure reads for many aggregates at once. */
    public static <K, R> AggregatePart<K, R> keyed(
            String table,
            Collection<R> loaded,
            Supplier<? extends Collection<R>> current,
            PartWriter<R> writer,
            HolderReader<K, R> reader) {
        final Function<R, K> key = reader.table()::keyOf;
        return taken(table, loaded, () -> Snapshot.of(Snapshot.index(current.get(), key)), writer, reader, () -> null);
    }

    /**
     * The same for a part that is taken as references to immutable values: its rows are built off the loop where they can
     * be, by the save after a failed one.
     */
    public static <K, R> AggregatePart<K, R> taken(
            String table,
            Collection<R> loaded,
            Supplier<? extends Snapshot<K, R>> snapshot,
            PartWriter<R> writer,
            HolderReader<K, R> reader,
            Supplier<?> state) {
        return new AggregatePart<>(
                table, Snapshot.index(loaded, reader.table()::keyOf), snapshot, writer, reader, null, state);
    }

    public String table() {
        return table;
    }

    PartWriter<R> writer() {
        return writer;
    }

    PartReader<K, R> reader() {
        return reader;
    }

    /** {@code null} when the rows never leave the aggregate. */
    MovableRows<K, R> movable() {
        return movable;
    }

    /** Inside a save's transaction: the rows the database holds of these keys, maybe with others. */
    Map<K, R> stored(Set<K> keys) {
        return reader.read(keys);
    }

    /** What has to be written now. */
    public RowChanges<K, R> changes() {
        return diff().changes();
    }

    /**
     * On the loop. The state of memory goes with the changes and is this part's only once they are committed: a save may
     * still run with older ones.
     */
    PartDiff<K, R> diff() {
        final Object now = state.get();
        if ((now != null) && (now == committedState)) {
            return PartDiff.of(RowChanges.none(now));
        }

        final Snapshot<K, R> taken = snapshot.get();
        final Predicate<K> destroyed = destroyed(taken);
        final Map<K, R> rows = saved;
        final RowChanges<K, R> gone = goneBeforeTheFirstSave(now);
        // Rows that are there already are compared here, which keeps a save with nothing to write on the loop.
        return taken instanceof TakenRows<K, R>
                ? PartDiff.of(changes(rows, taken, destroyed, gone))
                : PartDiff.later(() -> changes(rows, taken, destroyed, gone));
    }

    private static <K, R> RowChanges<K, R> changes(
            Map<K, R> saved, Snapshot<K, R> taken, Predicate<K> destroyed, RowChanges<K, R> gone) {
        final RowChanges<K, R> changes = RowChanges.of(saved, taken.rows(saved::get), destroyed);
        final Map<K, R> deletes = new HashMap<>(changes.deletes());
        deletes.putAll(gone.deletes());
        return changes.toBuilder()
                .deletes(deletes)
                .unstored(gone.unstored())
                .state(gone.state())
                .build();
    }

    // Destroyed entities this part never saved a row of: another aggregate may have, or nobody.
    private RowChanges<K, R> goneBeforeTheFirstSave(Object now) {
        final RowChanges<K, R> none = RowChanges.none(now);
        if ((movable == null) || movable.destroyed().isEmpty()) {
            return none;
        }
        final Map<K, R> deletes = new HashMap<>();
        final Set<K> unstored = new HashSet<>();
        for (K key : movable.destroyed()) {
            if (!saved.containsKey(key)) {
                final R stored = movable.storedRow(key);
                if (stored == null) {
                    unstored.add(key);
                } else {
                    deletes.put(key, stored);
                }
            }
        }
        return none.toBuilder().deletes(deletes).unstored(unstored).build();
    }

    /**
     * Only after a commit, with the changes as written: a failed write keeps the saved-rows, so the next diff finds the
     * same changes again.
     */
    public void committed(RowChanges<K, R> written) {
        apply(written, saved);
        forget(written);
    }

    private static <K, R> void apply(RowChanges<K, R> written, Map<K, R> saved) {
        saved.putAll(written.inserts());
        saved.putAll(written.updates());
        saved.keySet().removeAll(written.deletes().keySet());
        saved.keySet().removeAll(written.releases());
    }

    // What the save has settled: the state it took, and the marks of the destroyed.
    private void forget(RowChanges<K, R> written) {
        committedState = written.state();
        if (movable != null) {
            final Map<K, R> stored = new HashMap<>(written.inserts());
            stored.putAll(written.updates());
            movable.committed(Map.copyOf(stored), Set.copyOf(written.deletes().keySet()));
            // A mark made after the diff stays for the next save, even without a row to delete:
            // the save of its former holder may be about to insert one.
            movable.destroyed().removeAll(written.deletes().keySet());
            movable.destroyed().removeAll(written.unstored());
        }
    }

    /** After a commit of rows diffed against the database: memory and what was written are the saved-rows now. */
    void reconciled(Frozen<K, R> frozen, RowChanges<K, R> written) {
        saved = frozen.settled(written);
        forget(written);
        if (movable != null && !written.refused()) {
            // No row of these is left: this save deleted it, or a commit whose answer was lost had done so before. An
            // entity that kept the version of such a row would have it deleted or updated once more, in vain.
            movable.committed(Map.of(), frozen.getDestroyed());
            movable.destroyed().removeAll(frozen.getDestroyed());
        }
    }

    /**
     * Rows a value transaction committed: the next diff neither writes them again nor deletes a row the transaction
     * moved to another owner.
     */
    public void committedElsewhere(Map<K, R> written, Collection<K> removed) {
        // A copy: the writer may be comparing with these.
        final Map<K, R> next = new HashMap<>(saved);
        next.putAll(written);
        next.keySet().removeAll(removed);
        saved = next;
        committedState = null;
    }

    /**
     * Rows the database deleted along with a row that a value transaction removed. A row of the same key that memory
     * holds is new to the database: an update of it would change nothing, and without a word.
     */
    public void deletedElsewhere(Predicate<R> gone) {
        final List<K> keys = saved.entrySet().stream()
                .filter(row -> gone.test(row.getValue()))
                .map(Map.Entry::getKey)
                .toList();
        if (!keys.isEmpty()) {
            committedElsewhere(Map.of(), keys);
        }
    }

    /** The current rows and destroyed marks of one moment, for a write that diffs them off the loop. */
    Frozen<K, R> freeze() {
        final Snapshot<K, R> taken = snapshot.get();
        destroyed(taken);
        return new Frozen<>(taken, movable == null ? Set.of() : Set.copyOf(movable.destroyed()), state.get());
    }

    /** The keys whose rows another aggregate may still own in the database: those memory holds and those it destroyed. */
    Set<K> heldElsewhere(Frozen<K, R> frozen) {
        if (movable == null) {
            return Set.of();
        }
        final Set<K> held = new HashSet<>(frozen.rows().keySet());
        held.addAll(frozen.getDestroyed());
        return held;
    }

    /** Inside a save's transaction: what the database holds of this part alone. */
    Map<K, R> storedOf(Frozen<K, R> frozen) {
        return reader.read(heldElsewhere(frozen));
    }

    RowChanges<K, R> changesAgainstDatabase(Frozen<K, R> frozen) {
        return changesAgainst(storedOf(frozen), frozen);
    }

    /**
     * Memory wins over stored rows: a moving row is written under the stored version, or as new if the database has
     * none.
     */
    RowChanges<K, R> changesAgainst(Map<K, R> stored, Frozen<K, R> frozen) {
        if (movable == null) {
            return RowChanges.of(stored, frozen.rows()).toBuilder()
                    .state(frozen.getState())
                    .build();
        }
        final Map<K, R> inserts = new HashMap<>();
        final Map<K, R> updates = new HashMap<>();
        final Map<K, R> replaced = new HashMap<>();
        frozen.rows().forEach((key, row) -> {
            final R storedRow = stored.get(key);
            if (storedRow == null) {
                inserts.put(key, movable.rebase(row, null));
            } else if (!row.equals(storedRow)) {
                updates.put(key, movable.rebase(row, storedRow));
                replaced.put(key, storedRow);
            }
        });
        final RowChanges<K, R> left = RowChanges.of(stored, frozen.rows(), frozen.getDestroyed()::contains);
        return left.toBuilder()
                .inserts(inserts)
                .updates(updates)
                .replaced(replaced)
                .state(frozen.getState())
                .build();
    }

    /** @return the changes with the inserts and updates as the writer wrote them */
    RowChanges<K, R> upsert(RowChanges<K, R> changes) {
        return changes.toBuilder()
                .inserts(write(changes.inserts(), null))
                .updates(write(changes.updates(), changes.replaced()))
                .build();
    }

    void delete(RowChanges<K, R> changes) {
        if (!changes.deletes().isEmpty()) {
            writer.delete(changes.deletes().values());
        }
    }

    // A key in memory is no longer destroyed: its mark goes, so a later move is a release.
    private Predicate<K> destroyed(Snapshot<K, R> taken) {
        if (movable == null) {
            return key -> true;
        }
        if (!movable.destroyed().isEmpty()) {
            movable.destroyed().removeAll(taken.keys());
        }
        return Set.copyOf(movable.destroyed())::contains;
    }

    /** @param replaced {@code null} for rows the database does not have */
    private Map<K, R> write(Map<K, R> rows, Map<K, R> replaced) {
        if (rows.isEmpty()) {
            return rows;
        }
        final List<K> keys = List.copyOf(rows.keySet());
        final List<R> values = keys.stream().map(rows::get).toList();
        final List<R> written = replaced == null
                ? writer.insert(values)
                : writer.update(values, keys.stream().map(replaced::get).toList());
        final Map<K, R> byKey = new HashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            byKey.put(keys.get(i), written.get(i));
        }
        return byKey;
    }

    /** What a save off the loop diffs: the current rows and the destroyed marks of the moving rows among the left. */
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Frozen<K, R> {
        private final Snapshot<K, R> snapshot;

        @Getter(AccessLevel.PACKAGE)
        private final Set<K> destroyed;

        @Getter(AccessLevel.PACKAGE)
        private final Object state;

        private Map<K, R> rows;
        private Map<K, R> settled;

        /** Built once. The saved-rows are the loop's own, so nothing is compared with them here. */
        Map<K, R> rows() {
            if (rows == null) {
                rows = snapshot.rows(_ -> null);
            }
            return rows;
        }

        /** By the writer, once the rows are written, so that the loop has nothing left to copy. */
        void settle(RowChanges<K, R> written) {
            settled = new HashMap<>(rows());
            apply(written, settled);
        }

        /** The saved-rows after this save. */
        private Map<K, R> settled(RowChanges<K, R> written) {
            if (settled == null) {
                settle(written);
            }
            return settled;
        }
    }
}
