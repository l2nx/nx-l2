/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reads the rows of one holder; a save of many reads their table for all of them at once ({@link StoredRows}). */
public record HolderReader<K, R>(UUID holder, StoredTable<K, R> table) implements PartReader<K, R> {
    @Override
    public Map<K, R> read(Set<K> held) {
        return Snapshot.index(table.read(Set.of(holder), held), table::keyOf);
    }
}
