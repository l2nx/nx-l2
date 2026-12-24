/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Timers that end together, on {@link #cancelAll} or with the life of an owner. Capture the NPC or player in a
 * timer, not the event it came from, which would keep the whole event in memory.
 */
@SingleWriter
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class TimerScope {
    private static final Duration LONGEST = Duration.ofDays(1);

    private final List<Life> owners;
    private final ScriptGuard guard;
    private final Set<Timer> running = new LinkedHashSet<>();
    // A life knows the scope by this object, which therefore has to be one and the same.
    private final Runnable ending = this::cancelAll;

    /** Runs the code once. For an owner who is gone it never runs. */
    public void after(Duration delay, Runnable code) {
        WorldPartition.assertOwner();
        final Timer timer = new Timer(code, false);
        if (mayStart(delay)) {
            timer.future = WorldPartition.loop().schedule(timer, delay.toMillis(), TimeUnit.MILLISECONDS);
            keep(timer);
        }
    }

    /** Runs the code again and again, the first time after one period. */
    public void every(Duration period, Runnable code) {
        WorldPartition.assertOwner();
        every(period, period, code);
    }

    public void every(Duration first, Duration period, Runnable code) {
        WorldPartition.assertOwner();
        final Timer timer = new Timer(code, true);
        if (mayStart(first) && mayStart(period)) {
            timer.future = WorldPartition.loop()
                    .scheduleAtFixedRate(timer, first.toMillis(), period.toMillis(), TimeUnit.MILLISECONDS);
            keep(timer);
        }
    }

    /** Not once the last timer has run, or one of the owners is gone. */
    public boolean isRunning() {
        WorldPartition.assertOwner();
        return !running.isEmpty();
    }

    public void cancelAll() {
        WorldPartition.assertOwner();
        final List<Timer> all = new ArrayList<>(running);
        running.clear();
        owners.forEach(owner -> owner.forget(ending));
        all.forEach(timer -> timer.future.cancel(false));
    }

    private boolean mayStart(Duration delay) {
        if (delay.compareTo(LONGEST) > 0) {
            throw new IllegalArgumentException("A timer of " + delay + " would be lost with a restart: store the date");
        }
        return owners.stream().noneMatch(Life::isOver);
    }

    // A life holds a scope only while it has a timer: a permanent NPC would collect one for each talk.
    private void keep(Timer timer) {
        if (running.isEmpty()) {
            owners.forEach(owner -> owner.onEnd(ending));
        }
        running.add(timer);
    }

    private void drop(Timer timer) {
        running.remove(timer);
        if (running.isEmpty()) {
            owners.forEach(owner -> owner.forget(ending));
        }
    }

    @RequiredArgsConstructor
    private final class Timer implements Runnable {
        private final Runnable code;
        private final boolean repeats;
        private ScheduledFuture<?> future;

        @Override
        public void run() {
            if (!repeats) {
                drop(this);
            }
            // The class of a lambda names the script it stands in.
            guard.run(code.getClass().getNestHost().getSimpleName(), "timer", code);
        }
    }
}
