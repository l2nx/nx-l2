/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Map;
import java.util.Set;

/**
 * The rows of a part whose entities move between aggregates, such as items between characters: a key that leaves
 * memory has another holder now, unless its entity was destroyed. Used on the owning loop, except {@link #rebase}.
 */
public interface MovableRows<K, R> {
    /**
     * Keys of destroyed entities; the part drops one memory holds again, one whose delete committed and one with no
     * row to delete.
     */
    Set<K> destroyed();

    /**
     * The stored row of a destroyed entity, under the entity's own version: one that reached this aggregate after its
     * last commit has no saved row, and its delete goes by this one.
     *
     * @return {@code null} when the entity has no stored row
     */
    R storedRow(K destroyed);

    /**
     * The memory row as it overwrites a stored one after a failed save, on the task executor: memory wins, under the
     * stored row's version.
     *
     * @param stored {@code null} when the database has no row, so the memory row is written as new
     */
    R rebase(R memory, R stored);

    /** After a commit: memory takes the versions of the rows as written; {@code deleted} keys lost their rows. */
    void committed(Map<K, R> stored, Set<K> deleted);
}
