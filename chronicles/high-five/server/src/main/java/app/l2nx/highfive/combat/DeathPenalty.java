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
package app.l2nx.highfive.combat;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.List;

/** What a death may leave on a player: a passive skill that weakens it more with each level, until it is taken off. */
public final class DeathPenalty {
    private static final ComponentKey<Level> LEVEL = ComponentKey.of(Level.class);
    private static final int SKILL = 5_076;
    private static final int HIGHEST = 15;

    private DeathPenalty() {}

    private record Level(int value) {}

    /** The skill follows with {@link #applySkill}, once the skills of the class are in. */
    public static void load(Player player, int level) {
        setLevel(player, level);
    }

    public static int levelOf(Player player) {
        final Level level = LEVEL.get(player);
        return level == null ? 0 : level.value();
    }

    private static void setLevel(Player player, int level) {
        if (level > 0) {
            LEVEL.attach(player, new Level(level));
        } else {
            LEVEL.detach(player);
        }
    }

    public static void applySkill(Player player) {
        final int level = levelOf(player);
        Skills.grant(player, SkillSource.DEATH_PENALTY, level > 0 ? List.of(skill(level)) : List.of());
    }

    private static Skill skill(int level) {
        return SkillData.getInstance().getSkill(SKILL, level);
    }

    /** A death by a monster, or by a player while the dead one has karma, may raise it. */
    public static void risk(Player dead, Creature killer) {
        if (isSafe(dead)) {
            return;
        }
        double chance = GameSettings.DEATH_PENALTY.get().chance();
        if (killer.isRaid()) {
            chance *= dead.calcStat(Stat.REDUCE_DEATH_PENALTY_BY_RAID, 1);
        } else if (killer.isMonster()) {
            chance *= dead.calcStat(Stat.REDUCE_DEATH_PENALTY_BY_MOB, 1);
        } else if (killer.isPlayable()) {
            chance *= dead.calcStat(Stat.REDUCE_DEATH_PENALTY_BY_PVP, 1);
        }
        if ((ClockBridge.random().nextInt(1, 101) <= chance) && (!killer.isPlayable() || (Karma.of(dead) > 0))) {
            raise(dead);
        }
    }

    private static boolean isSafe(Player dead) {
        return dead.isResurrectSpecialAffected()
                || dead.isLucky()
                || EventPlayers.isOn(dead)
                || dead.isInsideZone(ZoneId.PVP)
                || dead.isInsideZone(ZoneId.SIEGE)
                || dead.isGM();
    }

    private static void raise(Player player) {
        final int level = levelOf(player);
        if (level < HIGHEST) {
            change(player, level + 1);
        }
    }

    /** One level less. */
    public static void lighten(Player player) {
        final int level = levelOf(player);
        if (level > 0) {
            change(player, level - 1);
        }
    }

    private static void change(Player player, int level) {
        setLevel(player, level);
        applySkill(player);
        player.getPort().emit(StatusIconsShown.of(player));
        player.tell(
                level > 0
                        ? MessageShown.builder(MessageKey.YOUR_DEATH_PENALTY_IS_NOW_LEVEL_S1)
                                .number(level)
                                .build()
                        : MessageShown.of(MessageKey.YOUR_DEATH_PENALTY_HAS_BEEN_LIFTED));
    }
}
