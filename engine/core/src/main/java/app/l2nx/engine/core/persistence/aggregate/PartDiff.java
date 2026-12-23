/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.function.Supplier;

/**
 * What an ordinary save writes of one part. Where the part is taken as a snapshot of values, the comparison with the
 * saved-rows is left to the writer; the loop then does not know yet whether there is anything to write.
 */
final class PartDiff<K, R> {
    private final Supplier<RowChanges<K, R>> comparison;
    private RowChanges<K, R> changes;

    private PartDiff(Supplier<RowChanges<K, R>> comparison, RowChanges<K, R> changes) {
        this.comparison = comparison;
        this.changes = changes;
    }

    static <K, R> PartDiff<K, R> of(RowChanges<K, R> changes) {
        return new PartDiff<>(null, changes);
    }

    /** @param comparison runs once, on any thread, and reads nothing the loop may change meanwhile */
    static <K, R> PartDiff<K, R> later(Supplier<RowChanges<K, R>> comparison) {
        return new PartDiff<>(comparison, null);
    }

    /** On the loop, before the save is handed over. */
    boolean isKnownToBeEmpty() {
        return (changes != null) && changes.isEmpty();
    }

    RowChanges<K, R> changes() {
        if (changes == null) {
            changes = comparison.get();
        }
        return changes;
    }
}
