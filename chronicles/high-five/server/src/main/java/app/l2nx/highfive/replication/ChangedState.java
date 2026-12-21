/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;

/** The changes of one creature that wait for one group of {@link Receivers}. */
@SingleWriter
public final class ChangedState {
    private final EnumSet<StateChange> pending = EnumSet.noneOf(StateChange.class);
    // Far in the past until the first send, which goes at once.
    private long sentAt = Long.MIN_VALUE;
    private long waitingSince;

    public void add(StateChange change, long now) {
        WorldPartition.assertOwner();
        if (pending.isEmpty()) {
            waitingSince = now;
        }
        pending.add(change);
    }

    public boolean isEmpty() {
        WorldPartition.assertOwner();
        return pending.isEmpty();
    }

    /** Game time at which the waiting changes may go. */
    public long dueAt(Duration interval) {
        WorldPartition.assertOwner();
        return sentAt + interval.toMillis();
    }

    /** Game time since which the oldest of the waiting changes waits. */
    public long waitingSince() {
        WorldPartition.assertOwner();
        return waitingSince;
    }

    /** A change marked while the taken ones are sent waits for the next send. */
    public Set<StateChange> takeAll(long now) {
        WorldPartition.assertOwner();
        final Set<StateChange> taken = EnumSet.copyOf(pending);
        pending.clear();
        sentAt = now;
        return taken;
    }

    public boolean take(StateChange change, long now) {
        WorldPartition.assertOwner();
        if (!pending.remove(change)) {
            return false;
        }
        sentAt = now;
        return true;
    }
}
