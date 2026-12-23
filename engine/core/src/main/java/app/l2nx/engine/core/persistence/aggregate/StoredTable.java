/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** A table that keeps rows of many aggregates, as those of all characters: one statement reads the rows of several. */
public interface StoredTable<K, R> {
    /**
     * Inside a save's transaction, on the task executor.
     *
     * @param held keys whose rows are read too, whoever holds them now; none for a table whose rows never leave their holder
     */
    Collection<R> read(Set<UUID> holders, Set<K> held);

    /** @return {@code null} for a row nobody holds */
    UUID holderOf(R row);

    K keyOf(R row);
}
