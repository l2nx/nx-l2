/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

/**
 * Aggregates with a write in flight (a value transaction, or a write-behind save from the taking of its rows on), at most one each; used only on the
 * owning partition's loop. Work that must not race a commit waits in {@link #whenIdle}.
 */
@Slf4j
public final class InFlightAggregates {
    private final Set<UUID> aggregates = new HashSet<>();
    private final Map<UUID, Queue<Runnable>> waiting = new HashMap<>();

    /** Refuses a second write of an aggregate: it would check the same pre-commit state as the first one. */
    public boolean tryBegin(UUID aggregateId) {
        return aggregates.add(aggregateId);
    }

    /**
     * Ends the write and runs the waiting work in arrival order, one task at a time: a task that begins a write again
     * holds back the rest, ahead of newer work.
     */
    public void end(UUID aggregateId) {
        if (!aggregates.remove(aggregateId)) {
            throw new IllegalStateException("No write in flight for " + aggregateId);
        }
        final Queue<Runnable> work = waiting.remove(aggregateId);
        while ((work != null) && !work.isEmpty()) {
            if (isInFlight(aggregateId)) {
                final Queue<Runnable> later = waiting.put(aggregateId, work);
                if (later != null) {
                    work.addAll(later);
                }
                return;
            }
            runIsolated(aggregateId, work.poll());
        }
    }

    public Set<UUID> aggregates() {
        return Set.copyOf(aggregates);
    }

    public boolean isInFlight(UUID aggregateId) {
        return aggregates.contains(aggregateId);
    }

    // A failing task must not skip the ones after it (the logout save) nor escape into the outcome handler.
    static void runIsolated(Object written, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Work waiting for the write of {} failed", written, e);
        }
    }

    public void whenIdle(UUID aggregateId, Runnable work) {
        if (!isInFlight(aggregateId)) {
            runIsolated(aggregateId, work);
            return;
        }
        waiting.computeIfAbsent(aggregateId, id -> new ArrayDeque<>()).add(work);
    }
}
