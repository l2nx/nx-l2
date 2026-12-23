/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * What a stop leaves behind without knowing it is stored.
 *
 * @param type of the aggregate that holds the rows
 * @param rows each table with the keys of its rows
 * @param failure of the last try, {@code null} when there was none
 */
@Builder(toBuilder = true)
public record Unsaved(String type, UUID id, String rows, Throwable failure) {
    /** Tables and keys of what no save has committed, empty when all is saved. */
    static String rowsOf(Aggregate aggregate) {
        try {
            return aggregate.parts().stream()
                    .map(Unsaved::rowsOf)
                    .filter(rows -> !rows.isEmpty())
                    .collect(Collectors.joining(", "));
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            return "that cannot be read: " + e;
        }
    }

    private static <K, R> String rowsOf(AggregatePart<K, R> part) {
        final RowChanges<K, R> changes = part.changes();
        final List<K> keys = new ArrayList<>(changes.inserts().keySet());
        keys.addAll(changes.updates().keySet());
        keys.addAll(changes.deletes().keySet());
        return keys.isEmpty() ? "" : part.table() + " " + keys;
    }
}
