/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.injection;

import app.l2nx.load.scenario.model.MeasuredPhase;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;

/**
 * Phase boundaries of one run in nanoseconds of the monotonic clock all load bots read; the run starts at creation.
 * The single rule of which samples the measured phase counts, so client, generator and server windows agree. With
 * levels, the measured phase is the union of the level windows.
 */
public final class RunTimeline {
    private final RunClock clock;
    private final int bots;
    private final int firstLevel;
    private final int increment;
    private final MeasuredPhase phase;
    private final CountDownLatch arriving;
    private final long start;
    private final long rampNanos;
    private final long levelRampNanos;
    private final long rampDownNanos;
    private final long steadyEnd;
    private final long end;
    private final long measuredStart;
    private final long measuredEnd;
    /** Zero once the window has its place: at once, unless it waits for an event. */
    private final CountDownLatch placed;
    /** The event of the window has come by so much after the warm-up; until it comes, the longest wait for it. */
    private volatile long late;

    private final long[] levelMeasuredStarts;
    private final long[] levelEnds;

    /** @throws IllegalArgumentException when the profile is invalid or its measured phase is empty */
    public RunTimeline(InjectionProfile profile, MeasuredPhase phase, RunClock clock) {
        this(profile, phase, null, clock);
    }

    /**
     * @param opensWithin the measured window waits for {@link #open()} after the warm-up, no longer than this; {@code null}
     *     for one that begins with the end of the warm-up
     * @throws IllegalArgumentException when the profile is invalid or its measured phase is empty
     */
    public RunTimeline(InjectionProfile profile, MeasuredPhase phase, Duration opensWithin, RunClock clock) {
        check(profile, phase, opensWithin);
        placed = new CountDownLatch(opensWithin == null ? 0 : 1);
        late = opensWithin == null ? 0 : opensWithin.toNanos();
        this.clock = clock;
        this.phase = phase;
        firstLevel = profile.bots();
        bots = profile.totalBots();
        rampNanos = profile.ramp().toNanos();
        final long warmUpNanos = profile.warmUp().toNanos();
        final long steadyNanos = profile.steady().toNanos();
        rampDownNanos = profile.rampDown().toNanos();
        arriving = new CountDownLatch(bots);
        start = clock.now();
        final InjectionProfile.Levels levels = profile.levels();
        if (levels == null) {
            increment = 0;
            levelRampNanos = 0;
            levelMeasuredStarts = new long[0];
            levelEnds = new long[0];
            final long steadyStart = start + rampNanos + warmUpNanos;
            steadyEnd = steadyStart + steadyNanos;
            if (phase == MeasuredPhase.STEADY) {
                measuredStart = steadyStart;
                measuredEnd = steadyEnd;
            } else {
                measuredStart = start;
                measuredEnd = start + rampNanos;
            }
        } else {
            final long durationNanos = levels.duration().toNanos();
            increment = levels.increment();
            levelRampNanos = levels.ramp().toNanos();
            final int count = levels.count();
            levelMeasuredStarts = new long[count];
            levelEnds = new long[count];
            long levelStart = start + rampNanos;
            for (int level = 0; level < count; level++) {
                levelMeasuredStarts[level] = levelStart + warmUpNanos;
                levelEnds[level] = levelStart + durationNanos;
                levelStart = levelEnds[level] + levelRampNanos;
            }
            steadyEnd = levelEnds[count - 1];
            measuredStart = levelMeasuredStarts[0];
            measuredEnd = steadyEnd;
        }
        end = steadyEnd + rampDownNanos;
    }

    /**
     * The constructor's checks, so a run can refuse a profile before it starts the clock by building the timeline.
     *
     * @throws IllegalArgumentException when the profile is invalid or its measured phase is empty
     */
    public static void check(InjectionProfile profile, MeasuredPhase phase, Duration opensWithin) {
        if (profile.bots() <= 0) {
            throw new IllegalArgumentException("A run needs at least one load bot: " + profile.bots());
        }
        final long rampNanos = nonNegative("ramp", profile.ramp());
        final long warmUpNanos = nonNegative("warm-up", profile.warmUp());
        final long steadyNanos = nonNegative("steady", profile.steady());
        nonNegative("ramp-down", profile.rampDown());
        if (phase == null) {
            throw new IllegalArgumentException("The measured phase is required");
        }
        final InjectionProfile.Levels levels = profile.levels();
        if (opensWithin != null) {
            nonNegative("longest wait for the measured window", opensWithin);
            if (levels != null || phase != MeasuredPhase.STEADY) {
                throw new IllegalArgumentException("Only one steady window can wait for an event");
            }
        }
        if (levels != null) {
            if (phase != MeasuredPhase.STEADY) {
                throw new IllegalArgumentException(
                        "A run with levels measures each level like a steady window, not the " + phase);
            }
            if (levels.duration().toNanos() <= warmUpNanos) {
                throw new IllegalArgumentException("A level of " + levels.duration()
                        + " leaves nothing to measure after the warm-up of " + profile.warmUp());
            }
            return;
        }
        switch (phase) {
            case STEADY -> {
                if (steadyNanos == 0) {
                    throw new IllegalArgumentException("A run measuring the steady window needs a positive steady");
                }
            }
            case RAMP -> {
                if (rampNanos == 0) {
                    throw new IllegalArgumentException("A run measuring the ramp needs a positive ramp");
                }
            }
            default -> throw new IllegalArgumentException("Unknown measured phase " + phase);
        }
    }

    private static long nonNegative(String name, Duration duration) {
        if (duration == null || duration.isNegative()) {
            throw new IllegalArgumentException("The " + name + " must be zero or positive: " + duration);
        }
        return duration.toNanos();
    }

    public long now() {
        return clock.now();
    }

    public long start() {
        return start;
    }

    public long measuredStart() {
        return measuredStart + late;
    }

    public boolean waitsForItsEvent() {
        return placed.getCount() > 0;
    }

    /**
     * The event came: the window begins now, or with the end of the warm-up. Only the first call counts, from any thread.
     *
     * @return whether the window begins with this very event
     */
    public synchronized boolean open() {
        final long after = clock.now() - measuredStart;
        if (!waitsForItsEvent() || after >= late) {
            return false;
        }
        late = Math.max(0, after);
        placed.countDown();
        return after >= 0;
    }

    /** @return whether the event came in time */
    public boolean awaitOpening() throws InterruptedException {
        return clock.await(placed, measuredStart + late);
    }

    /** Exclusive. In the ramp, samples run on past it until every load bot is done arriving. */
    public long measuredEnd() {
        return measuredEnd + late;
    }

    public long end() {
        return end + late;
    }

    public long startAt(int index) {
        checkIndex(index);
        if (index < firstLevel) {
            return start + share(rampNanos, index, firstLevel);
        }
        final int added = index - firstLevel;
        return levelEnds[added / increment] + share(levelRampNanos, added % increment, increment);
    }

    /** When a load bot that waited on the server list chooses its server: spread over {@code within} after the ramp. */
    public long entersAt(int index, Duration within) {
        checkIndex(index);
        return start + rampNanos + share(within.toNanos(), index, bots);
    }

    public long leaveAt(int index) {
        checkIndex(index);
        return steadyEnd + late + share(rampDownNanos, index, bots);
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= bots) {
            throw new IndexOutOfBoundsException("Load bot " + index + " of " + bots);
        }
    }

    private static long share(long span, int index, int of) {
        return Math.multiplyExact(span, index) / of;
    }

    /** Compared by difference: nanoTime values may be negative and only differences are meaningful. */
    public boolean inMeasured(long time) {
        if (levelEnds.length > 0) {
            return levelAt(time) >= 0;
        }
        final long shift = late;
        return time - measuredStart - shift >= 0 && time - measuredEnd - shift < 0;
    }

    /** The level whose measured window holds {@code time}; {@code -1} outside every one and in a run without levels. */
    public int levelAt(long time) {
        for (int level = 0; level < levelEnds.length; level++) {
            if (time - levelMeasuredStarts[level] >= 0 && time - levelEnds[level] < 0) {
                return level;
            }
        }
        return -1;
    }

    /** {@code 0} in a run without levels. */
    public int levels() {
        return levelEnds.length;
    }

    public int levelBots(int level) {
        Objects.checkIndex(level, levelEnds.length);
        return firstLevel + level * increment;
    }

    public long levelMeasuredStart(int level) {
        return levelMeasuredStarts[level];
    }

    public long levelEnd(int level) {
        return levelEnds[level];
    }

    /**
     * The whole arrival of a load bot belongs to the phase of its intended start, however late each sample completes:
     * a ramp arrival stalled into the steady window is not an action of a load bot already in the game.
     */
    public boolean countsArrival(int index) {
        return inMeasured(startAt(index));
    }

    public boolean countsAction(long time) {
        return phase == MeasuredPhase.STEADY && inMeasured(time);
    }

    /** In the ramp, counts while any load bot is still arriving, the same window as the server meters. */
    public boolean countsLag(long time) {
        return phase == MeasuredPhase.RAMP ? arriving.getCount() > 0 : inMeasured(time);
    }

    /** Called once per load bot, from any thread. */
    public void arrivalOver() {
        arriving.countDown();
    }

    /** The ramp is over once every load bot's arrival is over. */
    public boolean awaitMeasuredEnd(long time) throws InterruptedException {
        if (phase == MeasuredPhase.RAMP) {
            return clock.await(arriving, time);
        }
        final long windowEnd = measuredEnd();
        final boolean over = windowEnd - time <= 0;
        clock.sleepUntil(over ? windowEnd : time);
        return over;
    }
}
