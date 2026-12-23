/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.List;

/** Writes the rows of one part; every method runs inside the save's transaction, on the task executor. */
public interface PartWriter<R> {
    /** @return the rows as written, in the order given: a write may change a row, as a version bump does */
    List<R> insert(List<R> rows);

    List<R> update(List<R> rows);

    /**
     * For a writer that leaves out what has not changed.
     *
     * @param replaced what the database has in the place of each row, in the same order
     */
    default List<R> update(List<R> rows, List<R> replaced) {
        return update(rows);
    }

    /** @param rows the saved rows whose keys left memory */
    void delete(Collection<R> rows);
}
