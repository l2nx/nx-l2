/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;

/** A part that knows by the instance of its state that nothing changed, against a table that takes its writes. */
class PartStateTest {
    private static final int KEYS = 3;

    private final Map<Integer, Integer> table = new HashMap<>();
    private Map<Integer, Integer> memory = Map.of();
    private int built;

    private AggregatePart<Integer, Entry<Integer, Integer>> part = part(false);

    private PartDiff<Integer, Entry<Integer, Integer>> running;
    private AggregatePart.Frozen<Integer, Entry<Integer, Integer>> frozen;
    private boolean failedBefore;

    private final class Values implements Snapshot<Integer, Entry<Integer, Integer>> {
        private final Map<Integer, Integer> values = memory;

        @Override
        public Set<Integer> keys() {
            return values.keySet();
        }

        @Override
        public Map<Integer, Entry<Integer, Integer>> rows(Function<Integer, Entry<Integer, Integer>> saved) {
            built++;
            return Snapshot.index(values.entrySet(), Entry::getKey);
        }
    }

    /** @param byTheWriter whether the rows are built and compared off the loop */
    private AggregatePart<Integer, Entry<Integer, Integer>> part(boolean byTheWriter) {
        return AggregatePart.taken(
                "values",
                List.of(),
                () -> byTheWriter ? new Values() : Snapshot.of(new Values().rows(_ -> null)),
                null,
                new HolderReader<>(new UUID(0, 1), new Table()),
                () -> memory);
    }

    private final class Table implements StoredTable<Integer, Entry<Integer, Integer>> {
        @Override
        public Collection<Entry<Integer, Integer>> read(Set<UUID> holders, Set<Integer> held) {
            return table.entrySet();
        }

        @Override
        public UUID holderOf(Entry<Integer, Integer> row) {
            return new UUID(0, 1);
        }

        @Override
        public Integer keyOf(Entry<Integer, Integer> row) {
            return row.getKey();
        }
    }

    @Example
    void changes_shouldBuildNoRow_whileTheStateIsTheOneOfTheLastCommit() {
        change(1, 1);
        save();
        built = 0;

        assertThat(part.changes().isEmpty()).isTrue();
        assertThat(built).isZero();

        change(1, 2);
        assertThat(part.changes().updates()).containsOnlyKeys(1);
        assertThat(built).isOne();
    }

    @Example
    void changes_shouldCompareTheRows_whenATransactionWroteOneAndMemoryStayed() {
        change(1, 1);
        save();

        part.committedElsewhere(Map.of(1, Map.entry(1, 5)), List.of());

        assertThat(part.changes().updates()).containsOnlyKeys(1);
    }

    /** Each step is what the write-behind may do next; the last saves bring the table to the state of memory. */
    @Property
    void table_shouldEqualMemory_afterAnyOrderOfChangesSavesAndFailures(
            @ForAll boolean byTheWriter, @ForAll @Size(max = 40) List<@IntRange(max = 6) Integer> steps) {
        // jqwik runs all tries on one instance.
        table.clear();
        memory = Map.of();
        failedBefore = false;
        part = part(byTheWriter);
        int value = 0;
        for (int step : steps) {
            value++;
            switch (step) {
                case 0, 1 -> change(value % KEYS, value);
                case 2 -> remove(value % KEYS);
                // Asked whether there is something to save, also while a save runs.
                case 3 -> part.changes();
                case 4 -> take();
                case 5 -> finish(Outcome.values()[value % 3]);
                default -> writeElsewhere(value % KEYS, value);
            }
        }

        finish(Outcome.ANSWERED);
        save();

        assertThat(table).isEqualTo(memory);
    }

    private void change(int key, int value) {
        final Map<Integer, Integer> changed = new HashMap<>(memory);
        changed.put(key, value);
        memory = Map.copyOf(changed);
    }

    private void remove(int key) {
        final Map<Integer, Integer> changed = new HashMap<>(memory);
        changed.remove(key);
        memory = Map.copyOf(changed);
    }

    private void save() {
        take();
        finish(Outcome.ANSWERED);
    }

    private void take() {
        if (isRunning()) {
            return;
        }
        if (failedBefore) {
            frozen = part.freeze();
        } else {
            running = part.diff();
        }
    }

    private boolean isRunning() {
        return (running != null) || (frozen != null);
    }

    private enum Outcome {
        ANSWERED,
        /** Written, but the save counts as failed. */
        ANSWER_LOST,
        ROLLED_BACK
    }

    private void finish(Outcome outcome) {
        if (!isRunning()) {
            return;
        }
        // Off the loop, so memory may have changed since.
        final RowChanges<Integer, Entry<Integer, Integer>> changes =
                frozen == null ? running.changes() : part.changesAgainstDatabase(frozen);
        if (outcome != Outcome.ROLLED_BACK) {
            changes.inserts().forEach((key, row) -> table.put(key, row.getValue()));
            changes.updates().forEach((key, row) -> table.put(key, row.getValue()));
            table.keySet().removeAll(changes.deletes().keySet());
        }
        failedBefore = outcome != Outcome.ANSWERED;
        if (!failedBefore) {
            if (frozen == null) {
                part.committed(changes);
            } else {
                part.reconciled(frozen, changes);
            }
        }
        frozen = null;
        running = null;
    }

    /** A value transaction: it holds the aggregate, so no save runs, and none failed before it. */
    private void writeElsewhere(int key, int value) {
        if (isRunning() || failedBefore) {
            return;
        }
        save();
        table.put(key, value);
        change(key, value);
        part.committedElsewhere(Map.of(key, Map.entry(key, value)), List.of());
    }
}
