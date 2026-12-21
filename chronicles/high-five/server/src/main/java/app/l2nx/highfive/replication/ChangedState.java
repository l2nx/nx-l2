/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.EnumSet;
import java.util.Set;

@SingleWriter
public final class ChangedState {
    private final EnumSet<StateChange> pending = EnumSet.noneOf(StateChange.class);
    // Far in the past until the first send, which goes at once.
    private long sentAt = Long.MIN_VALUE;
    private long appearanceSentAt = Long.MIN_VALUE;
    private long stateWaitingSince;
    private long appearanceWaitingSince;

    public void add(StateChange change, long now) {
        WorldPartition.assertOwner();
        if (change == StateChange.APPEARANCE) {
            if (pending.add(change)) {
                appearanceWaitingSince = now;
            }
            return;
        }
        final int appearance = pending.contains(StateChange.APPEARANCE) ? 1 : 0;
        if (pending.size() == appearance) {
            stateWaitingSince = now;
        }
        pending.add(change);
    }

    /** Game time since which the changes just taken waited, the oldest of them. */
    public long waitingSince(Set<StateChange> taken) {
        WorldPartition.assertOwner();
        long since = Long.MAX_VALUE;
        for (StateChange change : taken) {
            since = Math.min(since, change == StateChange.APPEARANCE ? appearanceWaitingSince : stateWaitingSince);
        }
        return since;
    }

    public boolean isEmpty() {
        WorldPartition.assertOwner();
        return pending.isEmpty();
    }

    /** Game time at which the first of the waiting changes may go; {@link Long#MAX_VALUE} when none waits. */
    public long dueAt(ReplicationIntervals intervals) {
        WorldPartition.assertOwner();
        long dueAt = Long.MAX_VALUE;
        for (StateChange change : pending) {
            dueAt = Math.min(dueAt, dueAt(change, intervals));
        }
        return dueAt;
    }

    /** Takes what is due out: a change marked while the taken ones are sent waits for its next send. */
    public Set<StateChange> takeDue(long now, ReplicationIntervals intervals) {
        WorldPartition.assertOwner();
        final Set<StateChange> due = EnumSet.copyOf(pending);
        due.removeIf(change -> dueAt(change, intervals) > now);
        due.forEach(change -> take(change, now));
        return due;
    }

    public boolean take(StateChange change, long now) {
        WorldPartition.assertOwner();
        if (!pending.remove(change)) {
            return false;
        }
        if (change == StateChange.APPEARANCE) {
            appearanceSentAt = now;
        } else {
            sentAt = now;
        }
        return true;
    }

    private long dueAt(StateChange change, ReplicationIntervals intervals) {
        return (change == StateChange.APPEARANCE)
                ? appearanceSentAt + intervals.appearance().toMillis()
                : sentAt + intervals.state().toMillis();
    }
}
