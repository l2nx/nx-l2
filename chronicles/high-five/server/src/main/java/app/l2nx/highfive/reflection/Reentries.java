/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.reflection;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** When a character may enter an instance again. Times are wall-clock milliseconds. */
@Component
@RequiredArgsConstructor
public class Reentries implements PlayerLifecycle {
    /** The character may enter at any time. */
    public static final long NOT_LOCKED = -1;

    private final ReentryTable table;
    private final CharacterInstanceTimeRepository times;

    /** @return the end of the lock, possibly in the past, or {@link #NOT_LOCKED} */
    public static long lockedUntil(Player player, int templateId) {
        return ReentryLocks.KEY.require(player).getUntilByTemplate().getOrDefault(templateId, NOT_LOCKED);
    }

    /** @return a copy: the caller may unlock while it walks over them */
    public static Map<Integer, Long> locksOf(Player player) {
        return Collections.unmodifiableMap(
                new HashMap<>(ReentryLocks.KEY.require(player).getUntilByTemplate()));
    }

    /** @return the templates the player may not enter yet */
    public static List<Integer> lockedNow(Player player) {
        final long now = ClockBridge.wallMillis();
        return ReentryLocks.KEY.require(player).getUntilByTemplate().entrySet().stream()
                .filter(lock -> lock.getValue() > now)
                .map(Map.Entry::getKey)
                .toList();
    }

    public static void lock(Player player, int templateId, long until) {
        ReentryLocks.KEY.require(player).getUntilByTemplate().put(templateId, until);
    }

    public static void unlock(Player player, int templateId) {
        ReentryLocks.KEY.require(player).getUntilByTemplate().remove(templateId);
    }

    /** Locks the template of the instance for everybody who belongs to it, until its first reset, and tells them. */
    public static void lockAll(InstanceWorld world) {
        final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
        final OptionalLong until = firstReset(instance.getReenterData());
        if (until.isEmpty()) {
            return;
        }

        final MessageShown locked = MessageShown.of(
                MessageKey.INSTANCE_ZONE_RESTRICTED,
                new MessageParam.Text(InstanceManager.getInstance().getInstanceIdName(world.getTemplateId())));
        for (Player player : world.getAllowed()) {
            if (player != null) {
                lock(player, world.getTemplateId(), until.getAsLong());
                if (player.isOnline()) {
                    player.getPort().emit(locked);
                }
            }
        }
    }

    /** A reset some time from now beats those at an hour of the day. */
    private static OptionalLong firstReset(List<InstanceReenterTimeHolder> resets) {
        for (InstanceReenterTimeHolder reset : resets) {
            if (reset.getTime() > 0) {
                return OptionalLong.of(ClockBridge.wallMillis() + reset.getTime());
            }
        }
        return resets.stream().mapToLong(Reentries::nextReset).min();
    }

    /** The first moment after now at this hour and minute, on this day of the week if one is named. */
    static long nextReset(InstanceReenterTimeHolder reset) {
        final Clock clock = ClockBridge.wallClock();
        final ZonedDateTime now = clock.instant().atZone(clock.getZone());
        final ZonedDateTime today = now.with(LocalTime.of(reset.getHour(), reset.getMinute()));
        final ZonedDateTime ahead = today.isAfter(now) ? today : today.plusDays(1);
        final DayOfWeek day = reset.getDay();
        return (day == null ? ahead : ahead.with(TemporalAdjusters.nextOrSame(day)))
                .toInstant()
                .toEpochMilli();
    }

    /** The ended locks of all characters; must run before any character is loaded. */
    @StartupPass
    public void deleteEnded(Instant now) {
        WorldPartition.assertOwner();
        times.deleteExpired(now);
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        final long now = ClockBridge.wallMillis();
        final ReentryLocks locks = new ReentryLocks();
        saved.of(table).stream()
                .filter(row -> row.reenterAt().toEpochMilli() >= now)
                .forEach(row -> locks.getUntilByTemplate()
                        .put(row.id().instanceTemplateId(), row.reenterAt().toEpochMilli()));
        ReentryLocks.KEY.attach(player, locks);
    }
}
