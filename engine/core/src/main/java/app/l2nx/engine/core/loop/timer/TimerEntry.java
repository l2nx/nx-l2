/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import lombok.Getter;
import lombok.ToString;

@ToString(onlyExplicitlyIncluded = true)
public final class TimerEntry implements Comparable<TimerEntry> {
    static final int NOT_PENDING = -1;

    final TimerQueue queue;

    @Getter
    @ToString.Include
    TimerSpec spec;

    @ToString.Include
    private final long sequence;

    @Getter
    @ToString.Include
    long deadline;

    int index = NOT_PENDING;

    /** Its handler cancelled it while it fired, so a fixed-rate entry is not armed again. */
    boolean stopped;

    TimerEntry(TimerQueue queue, TimerSpec spec, long sequence, long deadline) {
        this.queue = queue;
        this.spec = spec;
        this.sequence = sequence;
        this.deadline = deadline;
    }

    boolean isPending() {
        return index != NOT_PENDING;
    }

    boolean isPeriodic() {
        return spec.period() > 0;
    }

    @Override
    public int compareTo(TimerEntry other) {
        final int byDeadline = Long.compare(deadline, other.deadline);
        return byDeadline != 0 ? byDeadline : Long.compare(sequence, other.sequence);
    }
}
