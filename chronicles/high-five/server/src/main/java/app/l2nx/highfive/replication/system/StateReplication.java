/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Damageable;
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
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@SingleWriter
@Slf4j
public final class StateReplication {
    private static final long NO_WAKE_UP = Long.MAX_VALUE;

    /**
     * Players told in one interval what the others are to them. In a siege of 2,500 each takes about half a millisecond of the loop and 50 KB: 20 of
     * them every 50 ms are a fifth of the loop and 20 MB/s, and the last one waits 6 s.
     */
    private static final int RELATIONS_PER_INTERVAL = 20;

    // In the order they are served.
    private final List<LaneQueue> queues;
    private final long budgetNanos;
    private final ReplicationMetrics metrics;
    private final LongSupplier nanoClock;
    private final StateSender sender;
    private long wakeUpAt = NO_WAKE_UP;
    // Of the player whose relations a pass had no time to finish; it goes on before the others.
    private BooleanSupplier restOfRelations;

    @RequiredArgsConstructor
    private static final class LaneQueue {
        private final ReplicationLane lane;
        private final Duration interval;
        private final int mostPerInterval;
        private long restsUntil = Long.MIN_VALUE;
        private final ReferenceLinkedOpenHashSet<Damageable> waiting = new ReferenceLinkedOpenHashSet<>();
    }

    /** @param nanoClock measures the budget of a pass */
    public StateReplication(
            ReplicationProperties properties, ReplicationMetrics metrics, LongSupplier nanoClock, StateSender sender) {
        queues = Arrays.stream(ReplicationLane.values())
                .map(lane -> new LaneQueue(
                        lane,
                        properties.interval(lane),
                        lane == ReplicationLane.RELATIONS ? RELATIONS_PER_INTERVAL : Integer.MAX_VALUE))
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

    public void mark(Damageable creature, StateChange change) {
        WorldPartition.assertOwner();
        creature.changedState(change.lane()).add(change, WorldPartition.loop().gameNow());
        queue(change).waiting.add(creature);
    }

    public void forget(Damageable creature) {
        WorldPartition.assertOwner();
        for (LaneQueue queue : queues) {
            if (queue.waiting.remove(creature)) {
                creature.changedState(queue.lane).takeAll(WorldPartition.loop().gameNow());
            }
        }
    }

    public void sendStatus(Damageable creature) {
        WorldPartition.assertOwner();
        // A door shows its HP to every viewer.
        sendNow(creature, creature.isDoor() ? StateChange.APPEARANCE : StateChange.STATUS);
    }

    public void sendNow(Damageable creature, StateChange change) {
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
            final LaneQueue queue = queues.get(i);
            // The answers have a budget of their own, once in an interval: in the fight they are for, the others leave
            // nothing.
            final boolean ownBudget = queue.lane == ReplicationLane.RELATIONS;
            // The rest of the pass belongs to the input and the systems of the next one.
            final long budget = Math.min(budgetNanos, world.passNanosLeft());
            next = Math.min(next, serve(queue, now, ownBudget ? nanoClock.getAsLong() : start, budget));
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
    private long serve(LaneQueue queue, long now, long start, long budget) {
        final boolean relations = queue.lane == ReplicationLane.RELATIONS;
        if (queue.waiting.isEmpty() && !(relations && restOfRelations != null)) {
            return NO_WAKE_UP;
        }
        if (now < queue.restsUntil) {
            return queue.restsUntil;
        }

        long next = NO_WAKE_UP;
        long longestWait = -1;
        int sent = 0;
        final boolean goesOn = relations && restOfRelations != null;
        if (goesOn) {
            sendRelations(start, budget);
        }
        // A send may mark this creature or another one again.
        try (ScratchBuffers.Snapshot<Damageable> walk = ScratchBuffers.snapshot(queue.waiting)) {
            for (int i = 0; i < walk.size(); i++) {
                if (relations && restOfRelations != null) {
                    break;
                }
                final Damageable creature = walk.get(i);
                final ChangedState state = creature.changedState(queue.lane);
                final long dueAt = state.dueAt(queue.interval);
                if (dueAt > now) {
                    next = Math.min(next, dueAt);
                    continue;
                }
                // At least one per pass, or a queue before it could starve this one.
                if ((goesOn || longestWait >= 0) && (nanoClock.getAsLong() - start >= budget)) {
                    next = now + 1;
                    break;
                }
                if (sent == queue.mostPerInterval) {
                    next = now + 1;
                    break;
                }
                sent++;
                // A mark of the startup work is later than the time of its pass.
                longestWait = Math.max(longestWait, Math.max(0, now - state.waitingSince()));
                // Marked again during the send, it goes behind the others.
                queue.waiting.remove(creature);
                final Set<StateChange> changes = state.takeAll(now);
                if (relations) {
                    // Only once the mark is taken: whoever still has it is passed over when one it sees changes, for it
                    // will be told of all. Between two parts a change of the part before would be lost.
                    restOfRelations = sender.relationsOf(creature);
                    sendRelations(start, budget);
                } else {
                    send(creature, changes);
                }
            }
        }
        if (goesOn || (relations && sent > 0)) {
            // Passes follow each other within a millisecond while a crowd fights: the limit is one of time, not of a
            // pass.
            queue.restsUntil = now + queue.interval.toMillis();
            next = queue.waiting.isEmpty() && restOfRelations == null ? NO_WAKE_UP : queue.restsUntil;
        }
        metrics.waiting(queue.lane, queue.waiting.size());
        if (longestWait >= 0) {
            metrics.sent(queue.lane, longestWait);
        }
        return next;
    }

    /** One part at least, and the others while there is time. */
    private void sendRelations(long start, long budget) {
        try {
            while (restOfRelations.getAsBoolean()) {
                if (nanoClock.getAsLong() - start >= budget) {
                    return;
                }
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem sending the relations of a player", e);
        }
        restOfRelations = null;
    }

    // A failure costs this creature its send, not the others and not the event that waits for it.
    private void send(Damageable creature, Set<StateChange> changes) {
        try {
            sender.send(creature, changes);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem sending the state of {}", creature, e);
        }
    }
}
