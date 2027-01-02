/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/** Work of each day at an hour of the wall clock, the same one also after the clocks have changed. */
public final class DailyTimer {
    private DailyTimer() {}

    public static void start(LocalTime time, Runnable work) {
        WorldPartition.assertOwner();
        final Loop world = WorldPartition.loop();
        final LocalDateTime now = LocalDateTime.ofInstant(Instant.ofEpochMilli(world.wallNow()), zoneOf(world));
        final LocalDateTime today = now.with(time);
        schedule(world, today.isBefore(now) ? today.plusDays(1) : today, work);
    }

    private static void schedule(Loop world, LocalDateTime next, Runnable work) {
        world.timers(TimeBase.WALL)
                .schedule(
                        next.atZone(zoneOf(world)).toInstant().toEpochMilli(),
                        TimerSpec.builder()
                                .handler((loop, entry) -> {
                                    schedule(loop, next.plusDays(1), work);
                                    work.run();
                                })
                                .build());
    }

    private static ZoneId zoneOf(Loop world) {
        return world.getClock().wallClock().getZone();
    }
}
