/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.clock.ClockBridge;
import java.time.Instant;

/**
 * How long a skill or an item is not ready.
 *
 * @param endsAtMillis in game time
 * @param endsAt the same on the wall clock. Taken once: a conversion at every save would follow the drift of the two
 *     clocks and rewrite the row
 */
public record Cooldown(long wholeMillis, long endsAtMillis, Instant endsAt) {
    static Cooldown startingNow(long millis) {
        final long end = ClockBridge.gameMillis() + millis;
        return new Cooldown(
                millis, end, Instant.ofEpochMilli(ClockBridge.clock().wallMillisAt(end)));
    }

    static Cooldown endingAt(long wholeMillis, Instant endsAt) {
        return new Cooldown(wholeMillis, ClockBridge.clock().gameMillisAtWall(endsAt.toEpochMilli()), endsAt);
    }

    /** Zero when it is over. */
    public long leftMillis() {
        return Math.max(0, endsAtMillis - ClockBridge.gameMillis());
    }

    /** @param gameMillis a moment of game time */
    public boolean isRunningAt(long gameMillis) {
        return gameMillis < endsAtMillis;
    }
}
