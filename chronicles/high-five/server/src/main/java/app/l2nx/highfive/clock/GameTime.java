/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.clock;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;

/** Clock arithmetic of game time without state; which thread may read which time is the rule of {@link ClockBridge}. */
public final class GameTime {
    public static final int TICKS_PER_SECOND = 10;
    public static final int MILLIS_IN_TICK = 1000 / TICKS_PER_SECOND;
    public static final int IG_DAYS_PER_DAY = 6;
    public static final int MILLIS_PER_IG_DAY = (3600000 * 24) / IG_DAYS_PER_DAY;
    public static final int SECONDS_PER_IG_DAY = MILLIS_PER_IG_DAY / 1000;
    public static final int TICKS_PER_IG_DAY = SECONDS_PER_IG_DAY * TICKS_PER_SECOND;

    /** The night begins at midnight. */
    public static final int NIGHT_END_HOUR = 6;

    private static final int MINUTES_PER_DAY = 24 * 60;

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

    public static boolean isNight() {
        return hour() < NIGHT_END_HOUR;
    }

    public static int minute() {
        return minutesOfDay() % 60;
    }

    /** The real time left until the next such moment of the in-game day, zero within that very minute. */
    public static Duration until(int hour, int minute) {
        return untilAt(ClockBridge.wallClock(), hour, minute);
    }

    static Duration untilAt(Clock wallClock, int hour, int minute) {
        final int minutes = Math.floorMod(hour * 60 + minute - minutesOfDayAt(wallClock), MINUTES_PER_DAY);
        return Duration.ofMinutes(minutes).dividedBy(IG_DAYS_PER_DAY);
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
