/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerEntry;
import app.l2nx.engine.core.loop.timer.TimerHandler;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

/**
 * One timer entry for both the ticks and the end of a buff. Unlike a fixed-rate timer, a late pass fires every owed
 * tick at its own deadline, in order with the other timers and input.
 */
@SingleWriter
final class BuffTimer implements TimerHandler {
    private static final long NEVER = Long.MAX_VALUE;

    private final BuffInfo buff;
    private final TimerSpec spec = TimerSpec.builder().handler(this).build();
    private final List<Ticks> ticks = new ArrayList<>(1);
    private long endsAt = NEVER;
    private TimerEntry entry;
    private boolean stopped;

    BuffTimer(BuffInfo buff) {
        this.buff = buff;
    }

    void endAt(long deadline) {
        endsAt = deadline;
        arm();
    }

    void tick(AbstractEffect effect, long firstAt, long period) {
        ticks.add(new Ticks(effect, period, firstAt));
        arm();
    }

    void stop() {
        stopped = true;
        cancel();
    }

    /** The ticks of the time in between are not owed: the creature was not in the world. */
    void resume(long now) {
        stopped = false;
        for (Ticks each : ticks) {
            if (each.nextAt <= now) {
                each.nextAt = TimerQueue.nextFixedRateDeadline(each.nextAt, each.period, now);
            }
        }
        arm();
    }

    @Override
    public void onTimer(Loop loop, TimerEntry fired) {
        WorldPartition.assertOwner();
        entry = null;
        final long at = fired.getDeadline();
        try {
            applyDueTicks(at);
        } finally {
            // A failed tick must cost neither the ticks after it nor the end of the buff.
            if (!stopped) {
                endOrRearm(fired, at);
            }
        }
    }

    private void applyDueTicks(long at) {
        for (int i = 0; (i < ticks.size()) && !stopped; i++) {
            final Ticks due = ticks.get(i);
            if (due.nextAt <= Math.min(at, endsAt)) {
                due.nextAt += due.period;
                buff.onTick(due.effect);
            }
        }
    }

    private void endOrRearm(TimerEntry fired, long at) {
        // A tick still due after a failed one runs first, a millisecond later.
        if ((endsAt <= at) && (nextTickAt() > endsAt)) {
            buff.expire();
            return;
        }
        final long next = nextDeadline();
        // A tick that changed the duration armed an entry of its own.
        if ((entry == null) && (next != NEVER)) {
            entry = fired;
            timers().rearm(fired, Math.max(next, at + 1));
        }
    }

    private void arm() {
        final long deadline = nextDeadline();
        if (stopped || ((entry != null) && (entry.getDeadline() == deadline))) {
            return;
        }
        cancel();
        if (deadline != NEVER) {
            entry = timers().schedule(deadline, spec);
        }
    }

    private void cancel() {
        if (entry != null) {
            timers().cancel(entry);
            entry = null;
        }
    }

    private long nextDeadline() {
        return Math.min(nextTickAt(), endsAt);
    }

    private long nextTickAt() {
        long next = NEVER;
        for (int i = 0, size = ticks.size(); i < size; i++) {
            next = Math.min(next, ticks.get(i).nextAt);
        }
        return next;
    }

    private static TimerQueue timers() {
        return WorldPartition.loop().timers(TimeBase.GAME);
    }

    /** The loop logs a failed tick with it. */
    @Override
    public String toString() {
        return "BuffTimer[" + buff + "]";
    }

    private static final class Ticks {
        private final AbstractEffect effect;
        private final long period;
        private long nextAt;

        private Ticks(AbstractEffect effect, long period, long nextAt) {
            this.effect = effect;
            this.period = period;
            this.nextAt = nextAt;
        }
    }
}
