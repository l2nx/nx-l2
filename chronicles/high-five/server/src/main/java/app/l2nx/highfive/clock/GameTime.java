/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clock;

import java.time.Clock;
import java.time.LocalTime;

/** Clock arithmetic of game time without state; which thread may read which time is the rule of {@link ClockBridge}. */
public final class GameTime {
    public static final int TICKS_PER_SECOND = 10;
    public static final int MILLIS_IN_TICK = 1000 / TICKS_PER_SECOND;
    public static final int IG_DAYS_PER_DAY = 6;
    public static final int MILLIS_PER_IG_DAY = (3600000 * 24) / IG_DAYS_PER_DAY;
    public static final int SECONDS_PER_IG_DAY = MILLIS_PER_IG_DAY / 1000;
    public static final int TICKS_PER_IG_DAY = SECONDS_PER_IG_DAY * TICKS_PER_SECOND;

    private GameTime() {}

    public static int ticks() {
        return ticksAt(ClockBridge.gameMillis());
    }

    static int ticksAt(long gameMillis) {
        return (int) (gameMillis / MILLIS_IN_TICK);
    }

    /** Minutes of the in-game day, 0 to 1439. */
    public static int minutesOfDay() {
        return minutesOfDayAt(ClockBridge.wallClock());
    }

    public static int hour() {
        return minutesOfDay() / 60;
    }

    public static int minute() {
        return minutesOfDay() % 60;
    }

    /**
     * Counts from the local time of day, not from the time elapsed since midnight: on a DST change day the two differ
     * by an hour, which is six in-game hours.
     */
    static int minutesOfDayAt(Clock wallClock) {
        final long realTicks = (LocalTime.now(wallClock).toNanoOfDay() / 1_000_000) / MILLIS_IN_TICK;
        return (int) ((realTicks % TICKS_PER_IG_DAY) / MILLIS_IN_TICK);
    }
}
