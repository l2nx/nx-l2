/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.ReplicationIntervals;
import app.l2nx.highfive.replication.StateChange;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public final class StateReplication {
    private static final long NO_WAKE_UP = Long.MAX_VALUE;
    private static final long NOTHING_SENT = -1;

    // Compared by identity, since an id can change; linked, so the order of a pass does not depend on it.
    private final ReferenceLinkedOpenHashSet<Creature> waiting = new ReferenceLinkedOpenHashSet<>();
    private final ReplicationIntervals intervals;
    private final long budgetNanos;
    private final ReplicationMetrics metrics;
    private final LongSupplier nanoClock;
    private long wakeUpAt = NO_WAKE_UP;

    /** @param nanoClock measures the budget of a pass */
    public StateReplication(ReplicationProperties properties, ReplicationMetrics metrics, LongSupplier nanoClock) {
        this.metrics = metrics;
        intervals = properties.intervals();
        budgetNanos = properties.passBudget().toNanos();
        this.nanoClock = nanoClock;
    }

    public void install(Loop world) {
        WorldPartition.assertOwner();
        world.addHook(PassPhase.REPLICATION, this::run);
    }

    public void mark(Creature creature, StateChange change) {
        WorldPartition.assertOwner();
        creature.changedState().add(change, WorldPartition.loop().gameNow());
        waiting.add(creature);
    }

    public void sendStatus(Creature creature) {
        WorldPartition.assertOwner();
        if (!creature.changedState()
                .take(StateChange.STATUS, WorldPartition.loop().gameNow())) {
            return;
        }
        stopWaitingIfSent(creature);
        send(creature, Set.of(StateChange.STATUS));
    }

    private void run(Loop world, long now) {
        if (now >= wakeUpAt) {
            wakeUpAt = NO_WAKE_UP;
        }
        if (waiting.isEmpty()) {
            return;
        }

        final long start = nanoClock.getAsLong();
        long next = NO_WAKE_UP;
        long longestWait = NOTHING_SENT;
        // A send may mark this creature or another one again.
        try (ScratchBuffers.Snapshot<Creature> walk = ScratchBuffers.snapshot(waiting)) {
            for (int i = 0; i < walk.size(); i++) {
                final Creature creature = walk.get(i);
                if (creature.changedState().dueAt(intervals) <= now) {
                    if (nanoClock.getAsLong() - start >= budgetNanos) {
                        next = now + 1;
                        break;
                    }
                    final Set<StateChange> due = creature.changedState().takeDue(now, intervals);
                    longestWait =
                            Math.max(longestWait, now - creature.changedState().waitingSince(due));
                    // Behind the others, so a creature that changes all the time cannot spend the budget of the rest.
                    waiting.addAndMoveToLast(creature);
                    stopWaitingIfSent(creature);
                    send(creature, due);
                }
                next = Math.min(next, creature.changedState().dueAt(intervals));
            }
        }
        metrics.waiting(waiting.size());
        if (longestWait != NOTHING_SENT) {
            metrics.sent(longestWait);
        }
        if (!waiting.isEmpty()) {
            wakeUp(world, now, Math.min(next, now + intervals.appearance().toMillis()));
        }
    }

    private void stopWaitingIfSent(Creature creature) {
        if (creature.changedState().isEmpty()) {
            waiting.remove(creature);
        }
    }

    // One timer for all who wait. It only makes the loop run a pass; the send is up to the phase.
    private void wakeUp(Loop world, long now, long at) {
        if (at < wakeUpAt) {
            wakeUpAt = at;
            world.schedule(() -> {}, at - now, TimeUnit.MILLISECONDS);
        }
    }

    // A failure costs this creature its send, not the others and not the event that waits for it.
    private static void send(Creature creature, Set<StateChange> changes) {
        try {
            creature.sendState(changes);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem sending the state of {}", creature, e);
        }
    }
}
