/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import app.l2nx.engine.core.loop.FailureHandler;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Pending timers of one time base in {@code (deadline, sequence)} order. The queue keeps no clock of its own, so a
 * wall clock set back only means a smaller {@code now}. Owner thread only.
 */
public final class TimerQueue {
    // A forgotten reference to a cancelled entry must not keep its handler, and so a departed player, in memory.
    private static final TimerSpec CANCELLED =
            TimerSpec.builder().handler((_, _) -> {}).build();

    private final TimerHeap heap = new TimerHeap();
    private final FailureHandler failures;
    private long nextSequence;
    private boolean running;
    private long runNow;
    private TimerEntry firing;

    private int overdue;

    public TimerQueue(FailureHandler failures) {
        this.failures = Objects.requireNonNull(failures, "failures");
    }

    /**
     * The deadline after {@code now} on the period grid of {@code deadline}: runs missed by a late pass are skipped, not
     * replayed in a burst, and the phase is kept.
     */
    public static long nextFixedRateDeadline(long deadline, long period, long now) {
        return deadline + period * (Math.max(0, now - deadline) / period + 1);
    }

    /**
     * While {@link #runDue} fires, the deadline is floored to {@code now + 1}, so a handler re-arming at a due deadline
     * cannot loop in one pass or starve the entries behind it. The returned entry carries the floored deadline.
     */
    public TimerEntry schedule(long deadline, TimerSpec spec) {
        final long armed = running ? Math.max(deadline, runNow + 1) : deadline;
        final TimerEntry entry = new TimerEntry(this, Objects.requireNonNull(spec, "spec"), nextSequence++, armed);
        heap.add(entry);
        return entry;
    }

    /**
     * Re-arms the firing one-shot entry at a later deadline. Unlike {@link #schedule} it is not floored: a deadline
     * already due can fire in this same run, in order with the other timers.
     */
    public void rearm(TimerEntry entry, long deadline) {
        if (entry != firing || entry.isPending() || entry.isPeriodic() || deadline <= entry.deadline) {
            throw new IllegalArgumentException("Timer entry " + entry + " cannot be armed again at " + deadline);
        }
        entry.deadline = deadline;
        heap.add(entry);
    }

    /**
     * {@code true} exactly when this call stops the entry from firing again: it was pending, or it is a fixed-rate entry
     * whose handler is running now.
     *
     * @throws IllegalArgumentException when the entry was scheduled on another queue
     */
    public boolean cancel(TimerEntry entry) {
        if (entry.queue != this) {
            throw new IllegalArgumentException("Timer entry " + entry + " belongs to another queue");
        }
        if (entry.isPending()) {
            heap.remove(entry);
            entry.spec = CANCELLED;
            return true;
        }
        if (entry == firing && entry.isPeriodic() && !entry.stopped) {
            entry.stopped = true;
            return true;
        }
        return false;
    }

    public int size() {
        return heap.size();
    }

    /** Every pending entry, in no particular order. */
    public void forEach(Consumer<TimerEntry> action) {
        heap.forEach(action);
    }

    /** The earliest pending deadline; {@link Long#MAX_VALUE} when nothing is pending. */
    public long nextDeadline() {
        final TimerEntry head = heap.peek();
        return head == null ? Long.MAX_VALUE : head.deadline;
    }

    /**
     * Fires the entries due by {@code until} in {@code (deadline, sequence)} order, asking {@code budgetSpent} after each
     * one, so a run always makes progress. Fired entries with a deadline before {@code lateBefore} count as overdue.
     *
     * @param until {@code now}, or earlier when the pass runs input that arrived before {@code now}
     */
    public int runDue(Loop loop, long until, long now, long lateBefore, Predicate<TimerEntry> budgetSpent) {
        running = true;
        runNow = now;
        int fired = 0;
        try {
            TimerEntry entry;
            while ((entry = heap.peek()) != null && entry.deadline <= until) {
                heap.remove(entry);
                if (!isCurrent(loop, entry)) {
                    continue;
                }
                if (entry.deadline < lateBefore) {
                    overdue++;
                }
                fire(loop, entry);
                fired++;
                if (entry.isPeriodic() && !entry.stopped && isCurrent(loop, entry)) {
                    entry.deadline = nextFixedRateDeadline(
                            entry.deadline, entry.getSpec().period(), now);
                    heap.add(entry);
                }
                if (budgetSpent.test(entry)) {
                    break;
                }
            }
        } finally {
            running = false;
        }
        return fired;
    }

    public int takeOverdue() {
        final int taken = overdue;
        overdue = 0;
        return taken;
    }

    private boolean isCurrent(Loop loop, TimerEntry entry) {
        try {
            return entry.getSpec().handler().isCurrent(loop, entry);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            failures.onFailure(PassPhase.DEADLINES, entry, e);
            return false;
        }
    }

    private void fire(Loop loop, TimerEntry entry) {
        firing = entry;
        try {
            entry.getSpec().handler().onTimer(loop, entry);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            failures.onFailure(PassPhase.DEADLINES, entry, e);
        } finally {
            firing = null;
        }
    }
}
