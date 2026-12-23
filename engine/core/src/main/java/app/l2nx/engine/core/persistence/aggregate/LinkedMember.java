/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.List;
import lombok.Builder;

/**
 * One aggregate of a linked save, as the loop took it.
 *
 * @param diffs of each part, {@code null} for a save that is compared with the database
 * @param frozen of each part, {@code null} for a save that is compared with the saved-rows
 */
@Builder(toBuilder = true)
record LinkedMember(Aggregate aggregate, List<PartDiff<?, ?>> diffs, List<AggregatePart.Frozen<?, ?>> frozen) {
    /** Whether it still serves a save of this aggregate: a character may have come back into memory as another one. */
    boolean isOf(Aggregate current, boolean againstDatabase) {
        return (aggregate == current) && ((frozen != null) == againstDatabase);
    }

    boolean isEmpty() {
        return (frozen == null) && diffs.stream().allMatch(PartDiff::isKnownToBeEmpty);
    }

    AggregateWriter.Member toWrite() {
        return frozen == null
                ? AggregateWriter.Member.diffed(aggregate, diffs)
                : AggregateWriter.Member.reconciled(aggregate, frozen);
    }
}
