/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Work for each at its time. Who dies together is due together, and a crowd is shown the end and the return of each: so they take turns.
 * Until its turn an entry can be cancelled or put off.
 */
@SingleWriter
final class DueInTurns<T> {
    /** Of what has no time. */
    static final long NEVER = Long.MAX_VALUE;

    private final Object2LongLinkedOpenHashMap<T> times = new Object2LongLinkedOpenHashMap<>();
    // However long the queue is, nobody stands in it twice.
    private final Set<T> queued = new ObjectOpenHashSet<>();
    private final Consumer<T> work;

    DueInTurns(Consumer<T> work) {
        this.work = work;
        times.defaultReturnValue(NEVER);
    }

    /** @param time of the game clock; takes the place of an earlier one */
    void put(T entry, long time) {
        WorldPartition.assertOwner();
        times.put(entry, time);
    }

    void cancel(T entry) {
        WorldPartition.assertOwner();
        times.removeLong(entry);
    }

    long timeOf(T entry) {
        WorldPartition.assertOwner();
        return times.getLong(entry);
    }

    /** Those that have a time now, also one that is due and waits for its turn. */
    List<T> entries() {
        WorldPartition.assertOwner();
        return List.copyOf(times.keySet());
    }

    void run() {
        WorldPartition.assertOwner();
        if (times.isEmpty()) {
            return;
        }

        try (ScratchBuffers.Snapshot<T> entries = ScratchBuffers.snapshot(times.keySet())) {
            for (T entry : entries) {
                if (isDue(entry) && queued.add(entry)) {
                    MassWork.run(Kind.CROWD, () -> take(entry));
                }
            }
        }
    }

    private void take(T entry) {
        queued.remove(entry);
        if (isDue(entry)) {
            // Before the work, which may give it a new time.
            times.removeLong(entry);
            work.accept(entry);
        }
    }

    private boolean isDue(T entry) {
        return ClockBridge.gameMillis() > times.getLong(entry);
    }
}
