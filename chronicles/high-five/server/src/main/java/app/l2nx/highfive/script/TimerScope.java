/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.MassWork;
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
 * Timers and pieces of {@link MassWork} that end together, on {@link #cancelAll} or with the life of an owner. Capture the
 * NPC or player in one, not the event it came from, which would keep the whole event in memory.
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
        final Timer timer = new Timer(code, "timer", code, false);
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
        final Timer timer = new Timer(code, "timer", code, true);
        if (mayStart(first) && mayStart(period)) {
            timer.future = WorldPartition.loop()
                    .scheduleAtFixedRate(timer, first.toMillis(), period.toMillis(), TimeUnit.MILLISECONDS);
            keep(timer);
        }
    }

    /**
     * Runs the code once as a piece of {@link MassWork}: one of many NPCs comes. Pieces keep their order, whichever scope they belong
     * to, so the last of a crowd is there when the piece behind it runs.
     */
    public void inTurn(Runnable code) {
        WorldPartition.assertOwner();
        inTurn(code, code);
    }

    /** @param script any lambda of the script the code works for: a failure names it */
    public void inTurn(Object script, Runnable code) {
        WorldPartition.assertOwner();
        if (isOver()) {
            return;
        }
        final Timer piece = new Timer(script, "piece", code, false);
        keep(piece);
        MassWork.run(MassWork.Kind.CROWD, () -> {
            if (running.contains(piece)) {
                piece.run();
            }
        });
    }

    /** Not once the last timer or piece has run, or one of the owners is gone. */
    public boolean isRunning() {
        WorldPartition.assertOwner();
        return !running.isEmpty();
    }

    public void cancelAll() {
        WorldPartition.assertOwner();
        final List<Timer> all = new ArrayList<>(running);
        running.clear();
        owners.forEach(owner -> owner.forget(ending));
        all.forEach(Timer::cancel);
    }

    private boolean mayStart(Duration delay) {
        if (delay.compareTo(LONGEST) > 0) {
            throw new IllegalArgumentException("A timer of " + delay + " would be lost with a restart: store the date");
        }
        return !isOver();
    }

    private boolean isOver() {
        return owners.stream().anyMatch(Life::isOver);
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
        // The class of a lambda names the script it stands in.
        private final Object script;
        private final String hook;
        private final Runnable code;
        private final boolean repeats;
        // Null for a piece, which waits for no time.
        private ScheduledFuture<?> future;

        private void cancel() {
            if (future != null) {
                future.cancel(false);
            }
        }

        @Override
        public void run() {
            if (!repeats) {
                drop(this);
            }
            guard.run(script.getClass().getNestHost().getSimpleName(), hook, code);
        }
    }
}
