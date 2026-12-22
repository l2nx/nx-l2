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
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@SingleWriter
@Slf4j
public final class StateReplication {
    private static final long NO_WAKE_UP = Long.MAX_VALUE;

    // In the order they are served.
    private final List<LaneQueue> queues;
    private final long budgetNanos;
    private final ReplicationMetrics metrics;
    private final LongSupplier nanoClock;
    private final StateSender sender;
    private long wakeUpAt = NO_WAKE_UP;

    @RequiredArgsConstructor
    private static final class LaneQueue {
        private final ReplicationLane lane;
        private final Duration interval;
        private final ReferenceLinkedOpenHashSet<Creature> waiting = new ReferenceLinkedOpenHashSet<>();
    }

    /** @param nanoClock measures the budget of a pass */
    public StateReplication(
            ReplicationProperties properties, ReplicationMetrics metrics, LongSupplier nanoClock, StateSender sender) {
        queues = Arrays.stream(ReplicationLane.values())
                .map(lane -> new LaneQueue(lane, properties.interval(lane)))
                .toList();
        budgetNanos = properties.passBudget().toNanos();
        this.metrics = metrics;
        this.nanoClock = nanoClock;
        this.sender = sender;
    }

    public void install(Loop world) {
        WorldPartition.assertOwner();
        world.addHook(PassPhase.REPLICATION, this::run);
    }

    public void mark(Creature creature, StateChange change) {
        WorldPartition.assertOwner();
        creature.changedState(change.lane()).add(change, WorldPartition.loop().gameNow());
        queue(change).waiting.add(creature);
    }

    public void sendStatus(Creature creature) {
        WorldPartition.assertOwner();
        // A door shows its HP to every viewer.
        sendNow(creature, creature.isDoor() ? StateChange.APPEARANCE : StateChange.STATUS);
    }

    public void sendNow(Creature creature, StateChange change) {
        WorldPartition.assertOwner();
        final ChangedState state = creature.changedState(change.lane());
        if (!state.take(change, WorldPartition.loop().gameNow())) {
            return;
        }
        if (state.isEmpty()) {
            queue(change).waiting.remove(creature);
        }
        send(creature, Set.of(change));
    }

    private LaneQueue queue(StateChange change) {
        return queues.get(change.lane().ordinal());
    }

    private void run(Loop world, long now) {
        if (now >= wakeUpAt) {
            wakeUpAt = NO_WAKE_UP;
        }
        final long start = nanoClock.getAsLong();
        long next = NO_WAKE_UP;
        for (int i = 0; i < queues.size(); i++) {
            next = Math.min(next, serve(queues.get(i), now, start));
        }
        // Whatever a send marked, in either queue.
        for (int i = 0; i < queues.size(); i++) {
            final LaneQueue queue = queues.get(i);
            if (!queue.waiting.isEmpty()) {
                next = Math.min(next, now + queue.interval.toMillis());
            }
        }
        if (next < wakeUpAt) {
            wakeUpAt = next;
            // One timer for all who wait. It only makes the loop run a pass; the send is up to the phase.
            world.schedule(() -> {}, next - now, TimeUnit.MILLISECONDS);
        }
    }

    /** Returns the game time at which the first of those left may go. */
    private long serve(LaneQueue queue, long now, long start) {
        if (queue.waiting.isEmpty()) {
            return NO_WAKE_UP;
        }

        long next = NO_WAKE_UP;
        long longestWait = -1;
        // A send may mark this creature or another one again.
        try (ScratchBuffers.Snapshot<Creature> walk = ScratchBuffers.snapshot(queue.waiting)) {
            for (int i = 0; i < walk.size(); i++) {
                final Creature creature = walk.get(i);
                final ChangedState state = creature.changedState(queue.lane);
                final long dueAt = state.dueAt(queue.interval);
                if (dueAt > now) {
                    next = Math.min(next, dueAt);
                    continue;
                }
                // At least one per pass, or a queue before it could starve this one.
                if ((longestWait >= 0) && (nanoClock.getAsLong() - start >= budgetNanos)) {
                    next = now + 1;
                    break;
                }
                // A mark of the startup work is later than the time of its pass.
                longestWait = Math.max(longestWait, Math.max(0, now - state.waitingSince()));
                // Marked again during the send, it goes behind the others.
                queue.waiting.remove(creature);
                send(creature, state.takeAll(now));
            }
        }
        metrics.waiting(queue.lane, queue.waiting.size());
        if (longestWait >= 0) {
            metrics.sent(queue.lane, longestWait);
        }
        return next;
    }

    // A failure costs this creature its send, not the others and not the event that waits for it.
    private void send(Creature creature, Set<StateChange> changes) {
        try {
            sender.send(creature, changes);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem sending the state of {}", creature, e);
        }
    }
}
