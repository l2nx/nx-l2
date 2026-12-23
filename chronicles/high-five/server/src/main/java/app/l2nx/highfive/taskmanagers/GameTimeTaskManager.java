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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerHandler;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.managers.DayNightSpawnManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.OnDayNightChange;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.Skills;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.concurrent.TimeUnit;

/**
 * @author Forsaiken, Mobius
 */
@SingleWriter
public class GameTimeTaskManager {
    private static final int NIGHT_END_HOUR = 6;
    private static final long IG_DAY_NANOS = TimeUnit.MILLISECONDS.toNanos(GameTime.MILLIS_PER_IG_DAY);
    private static final long NIGHT_NANOS = IG_DAY_NANOS * NIGHT_END_HOUR / 24;

    private final TimerHandler dayChange = (loop, entry) -> follow(loop);

    private boolean night;

    protected GameTimeTaskManager() {}

    public void start() {
        WorldPartition.assertOwner();
        follow(WorldPartition.loop());
    }

    public boolean isNight() {
        WorldPartition.assertOwner();
        return night;
    }

    private void follow(Loop world) {
        final ZonedDateTime now = Instant.ofEpochMilli(world.wallNow())
                .atZone(world.getClock().wallClock().getZone());
        // Armed before the listeners run: one that throws must not stop day and night until a restart.
        world.timers(TimeBase.WALL)
                .schedule(
                        nextChangeAt(now).toEpochMilli(),
                        TimerSpec.builder().handler(dayChange).build());

        final boolean nightNow = isNightAt(now.toLocalTime());
        if (nightNow != night) {
            night = nightNow;
            onChange(night);
        }
    }

    void onChange(boolean night) {
        for (Player player : World.getPlayers()) {
            if (player.getRace() == Race.DARK_ELF) {
                MassWork.run(Kind.HOUR, () -> {
                    // The next change has its own turn behind this one.
                    if (player.isOnline() && night == this.night) {
                        changeShadowSense(player, night);
                    }
                });
            }
        }

        DayNightSpawnManager.getInstance().notifyChangeMode();

        if (EventDispatcher.getInstance().hasListener(EventType.ON_DAY_NIGHT_CHANGE)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnDayNightChange(night));
        }
    }

    private static void changeShadowSense(Player player, boolean night) {
        final Skill shadowSense = player.getKnownSkill(CommonSkill.SHADOW_SENSE.getId());
        if (shadowSense == null) {
            return;
        }
        if (night) {
            player.tell(MessageShown.builder(MessageKey.IT_IS_NOW_MIDNIGHT_AND_THE_EFFECT_OF_S1_CAN_BE_FELT)
                    .skill(shadowSense.getId(), shadowSense.getLevel())
                    .build());
            Skills.renew(player, shadowSense.getId());
        } else {
            player.tell(MessageShown.builder(MessageKey.IT_IS_DAWN_AND_THE_EFFECT_OF_S1_WILL_NOW_DISAPPEAR)
                    .skill(shadowSense.getId(), shadowSense.getLevel())
                    .build());
            player.getEffectList().stopSkillEffects(SkillFinishType.NORMAL, shadowSense);
        }
    }

    /** The first six in-game hours, in local time of day as {@link GameTime#minutesOfDay} counts them. */
    static boolean isNightAt(LocalTime localTime) {
        return localTime.toNanoOfDay() % IG_DAY_NANOS < NIGHT_NANOS;
    }

    /**
     * Counted in local time of day, as {@link #isNightAt} counts. A change inside a DST gap moves to the gap's end; in
     * a repeated hour the current offset is kept, so the change is not placed before now.
     */
    static Instant nextChangeAt(ZonedDateTime now) {
        final long intoGameDay = now.toLocalTime().toNanoOfDay() % IG_DAY_NANOS;
        final long untilChange = intoGameDay < NIGHT_NANOS ? NIGHT_NANOS - intoGameDay : IG_DAY_NANOS - intoGameDay;
        return ZonedDateTime.ofLocal(now.toLocalDateTime().plusNanos(untilChange), now.getZone(), now.getOffset())
                .toInstant();
    }

    public static GameTimeTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final GameTimeTaskManager INSTANCE = new GameTimeTaskManager();
    }
}
