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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.function.Predicate;

/** What happens at the door of an instance, for old and new scripts alike. */
public final class ReflectionEntry {
    private static final long NO_TIME_SET = -1;

    private ReflectionEntry() {}

    /** Puts the player into the instance. */
    @FunctionalInterface
    public interface Arrival {
        /** @param first whether the instance was made for this entry */
        void arrive(Player player, InstanceWorld world, boolean first);
    }

    /**
     * Into the instance of the template the player already belongs to, or into a new one.
     *
     * @param mayCreate asked before a new instance is made; it tells the player what is missing
     */
    public static void enter(Player player, int templateId, Predicate<Player> mayCreate, Arrival arrival) {
        final InstanceWorld existingWorld = InstanceManager.getInstance().getPlayerWorld(player);
        if (existingWorld != null) {
            if (existingWorld.getTemplateId() != templateId) {
                if (existingWorld.getPlayersCount() > 0) {
                    player.getPort().emit(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
                    return;
                }

                existingWorld.destroy();
            }

            arrival.arrive(player, existingWorld, false);

            final Instance instance = InstanceManager.getInstance().getInstance(existingWorld.getInstanceId());
            if (instance.isRemoveBuffEnabled()) {
                removeBuffs(player, existingWorld);
            }

            if (!instance.getEnterLocs().isEmpty()) {
                player.teleToLocation(instance.getEnterLocs().getFirst(), existingWorld.getInstanceId(), 0);
            }
        } else if (mayCreate.test(player)) {
            final InstanceWorld newWorld = new InstanceWorld();
            newWorld.setInstance(InstanceManager.getInstance().createDynamicInstance(templateId));
            InstanceManager.getInstance().addWorld(newWorld);
            arrival.arrive(player, newWorld, true);

            final Instance instance = InstanceManager.getInstance().getInstance(newWorld.getInstanceId());
            if (instance.getReenterType() == InstanceReenterType.ON_ENTER) {
                limitReentry(newWorld);
            }

            if (instance.isRemoveBuffEnabled()) {
                removeBuffs(newWorld);
            }

            if (!instance.getEnterLocs().isEmpty()) {
                player.teleToLocation(instance.getEnterLocs().getFirst(), newWorld.getInstanceId(), 0);
            }
        }
    }

    /** Tells everybody of the instance when they may enter its template again. */
    public static void limitReentry(InstanceWorld world) {
        final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
        final List<InstanceReenterTimeHolder> reenterDataList = instance.getReenterData();

        long earliestReenterTime = NO_TIME_SET;

        for (InstanceReenterTimeHolder reenterData : reenterDataList) {
            if (reenterData.getTime() > 0) {
                earliestReenterTime = ClockBridge.wallMillis() + reenterData.getTime();
                break;
            }

            final long reset = nextReset(reenterData);
            if ((earliestReenterTime == NO_TIME_SET) || (reset < earliestReenterTime)) {
                earliestReenterTime = reset;
            }
        }

        if (earliestReenterTime > 0) {
            setReentry(world, earliestReenterTime);
        }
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

    public static void removeBuffs(InstanceWorld world) {
        for (Player player : world.getAllowed()) {
            if (player != null) {
                removeBuffs(player, world);
            }
        }
    }

    private static void setReentry(InstanceWorld world, long timeInMilliseconds) {
        for (Player player : world.getAllowed()) {
            if (player != null) {
                InstanceManager.getInstance().setInstanceTime(player, world.getTemplateId(), timeInMilliseconds);
                if (player.isOnline()) {
                    final String instanceName = InstanceManager.getInstance().getInstanceIdName(world.getTemplateId());
                    player.getPort()
                            .emit(MessageShown.of(
                                    MessageKey.INSTANCE_ZONE_RESTRICTED, new MessageParam.Text(instanceName)));
                }
            }
        }
    }

    private static void removeBuffs(Player player, InstanceWorld world) {
        final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
        switch (instance.getRemoveBuffType()) {
            case ALL: {
                player.stopAllEffectsExceptThoseThatLastThroughDeath();

                final Summon summon = player.getSummon();
                if (summon != null) {
                    summon.stopAllEffectsExceptThoseThatLastThroughDeath();
                }
                break;
            }
            case WHITELIST: {
                for (BuffInfo buffInfo : player.getEffectList().getBuffs()) {
                    if (!instance.isBuffException(buffInfo.getSkill().getId())) {
                        buffInfo.getEffected()
                                .getEffectList()
                                .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                    }
                }

                final Summon summon = player.getSummon();
                if (summon != null) {
                    for (BuffInfo buffInfo : summon.getEffectList().getBuffs()) {
                        if (!instance.isBuffException(buffInfo.getSkill().getId())) {
                            buffInfo.getEffected()
                                    .getEffectList()
                                    .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                        }
                    }
                }
                break;
            }
            case BLACKLIST: {
                for (BuffInfo buffInfo : player.getEffectList().getBuffs()) {
                    if (instance.isBuffException(buffInfo.getSkill().getId())) {
                        buffInfo.getEffected()
                                .getEffectList()
                                .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                    }
                }

                final Summon summon = player.getSummon();
                if (summon != null) {
                    for (BuffInfo buffInfo : summon.getEffectList().getBuffs()) {
                        if (instance.isBuffException(buffInfo.getSkill().getId())) {
                            buffInfo.getEffected()
                                    .getEffectList()
                                    .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                        }
                    }
                }
                break;
            }
        }
    }
}
