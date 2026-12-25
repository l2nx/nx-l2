/*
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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.Shutdown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ScheduledRestartSettings;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Gigi, Mobius
 */
@Slf4j
public class ServerRestartManager {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    @Getter
    private final String nextRestartTime;

    protected ServerRestartManager() {
        final ScheduledRestartSettings settings = GameSettings.SCHEDULED_RESTART.get();
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime next = next(now, settings.times(), settings.days());
        nextRestartTime = isEveryDay(settings.days())
                ? TIME_FORMAT.format(next)
                : DateTimeFormatter.ofPattern(
                                "MMMM d'" + getDayNumberSuffix(next.getDayOfMonth()) + "' HH:mm", Locale.UK)
                        .format(next);
        WorldPartition.loop()
                .schedule(
                        () -> Shutdown.getInstance()
                                .startShutdown(
                                        null,
                                        Math.toIntExact(settings.countdown().toSeconds()),
                                        true),
                        Duration.between(now, next).minus(settings.countdown()).toMillis(),
                        TimeUnit.MILLISECONDS);
        log.info("Scheduled server restart at {}.", next);
    }

    private static boolean isEveryDay(Set<DayOfWeek> days) {
        return days.isEmpty() || (days.size() == DayOfWeek.values().length);
    }

    static ZonedDateTime next(ZonedDateTime now, List<LocalTime> times, Set<DayOfWeek> days) {
        return times.stream()
                .map(time -> {
                    ZonedDateTime day = now.with(time);
                    while (day.isBefore(now) || !(days.isEmpty() || days.contains(day.getDayOfWeek()))) {
                        day = day.plusDays(1);
                    }
                    return day;
                })
                .min(Comparator.naturalOrder())
                .orElseThrow();
    }

    private static String getDayNumberSuffix(int day) {
        switch (day) {
            case 1:
            case 21:
            case 31: {
                return "st";
            }
            case 2:
            case 22: {
                return "nd";
            }
            case 3:
            case 23: {
                return "rd";
            }
            default: {
                return "th";
            }
        }
    }

    public static ServerRestartManager getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ServerRestartManager INSTANCE = new ServerRestartManager();
    }
}
