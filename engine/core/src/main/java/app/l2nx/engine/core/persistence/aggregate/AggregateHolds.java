/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Set;
import java.util.UUID;

/** Holds aggregates whose rows a value transaction writes from memory. Owning loop only. */
public interface AggregateHolds {
    /**
     * Keeps every other write of the aggregates waiting until {@link #end}. What memory has not saved yet commits
     * first, all of them in one transaction: the value transaction writes a row as memory has it, and a crash after it
     * would keep one end of an unsaved change. The save takes memory during this call, so the caller captures its rows
     * in the same task; what changes later waits for the next save.
     *
     * @param held called once they are held, at once when nothing was unsaved; an unregistered aggregate has no memory
     *     to save and is held all the same
     * @param refused called when another write has one of them or the save failed; none is held then
     */
    void hold(Set<UUID> aggregateIds, Runnable held, Runnable refused);

    void end(Set<UUID> aggregateIds);
}
