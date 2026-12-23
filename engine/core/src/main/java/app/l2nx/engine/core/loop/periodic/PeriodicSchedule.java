/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.periodic;

import app.l2nx.engine.core.loop.FailureHandler;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Owner thread only. */
public final class PeriodicSchedule {
    private final List<Slot> slots = new ArrayList<>();
    private Slot slowest;
    private long slowestNanos;

    public void add(String name, Duration cadence, PeriodicSystem system, long now, PeriodicMetrics metrics) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(system, "system");
        final long cadenceMillis = cadence.toMillis();
        if (cadenceMillis < 1) {
            throw new IllegalArgumentException("Cadence of system " + name + " must be at least 1 ms: " + cadence);
        }
        for (Slot slot : slots) {
            if (slot.name.equals(name)) {
                throw new IllegalArgumentException("System already registered: " + name);
            }
        }
        slots.add(new Slot(name, system, cadenceMillis, metrics.system(name), now + cadenceMillis));
    }

    /** Every system runs next one cadence after {@code now}; the time before it counts no skipped runs. */
    public void restart(long now) {
        slots.forEach(slot -> slot.next = now + slot.cadence);
    }

    public long nextDue() {
        long next = Long.MAX_VALUE;
        for (int i = 0; i < slots.size(); i++) {
            next = Math.min(next, slots.get(i).next);
        }
        return next;
    }

    public void beginPass() {
        slowest = null;
        slowestNanos = 0;
    }

    /** Of the systems that ran in this pass, {@code null} when none did. */
    public String slowestName() {
        return slowest == null ? null : slowest.name;
    }

    public long slowestNanos() {
        return slowestNanos;
    }

    public void runDue(Loop loop, long now, PeriodicMetrics metrics, FailureHandler failures) {
        for (int i = 0; i < slots.size(); i++) {
            final Slot slot = slots.get(i);
            if (now < slot.next) {
                continue;
            }
            final long start = metrics.monotonicTime();
            try {
                slot.system.run(loop, now);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                failures.onFailure(PassPhase.SYSTEMS, slot.name, e);
            }
            final long nanos = metrics.monotonicTime() - start;
            slot.meters.recordRun(nanos);
            if ((slowest == null) || (nanos > slowestNanos)) {
                slowest = slot;
                slowestNanos = nanos;
            }
            // Missed runs are skipped, not replayed in a burst; the next run stays on the cadence grid.
            final long missed = (now - slot.next) / slot.cadence;
            if (missed > 0) {
                slot.meters.recordSkipped(missed);
            }
            slot.next += slot.cadence * (missed + 1);
        }
    }

    private static final class Slot {
        private final String name;
        private final PeriodicSystem system;
        private final long cadence;
        private final PeriodicMetrics.SystemMeters meters;
        private long next;

        private Slot(String name, PeriodicSystem system, long cadence, PeriodicMetrics.SystemMeters meters, long next) {
            this.name = name;
            this.system = system;
            this.cadence = cadence;
            this.meters = meters;
            this.next = next;
        }
    }
}
