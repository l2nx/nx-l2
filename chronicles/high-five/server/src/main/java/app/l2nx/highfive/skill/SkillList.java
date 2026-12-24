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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillLearn;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** The window of skills. Many changes one after another make one list. */
public final class SkillList {
    private static final ComponentKey<Waiting> WAITING = ComponentKey.of(Waiting.class);
    private static final int UNTIL_SHOWN_MILLIS = 300;

    private SkillList() {}

    private record Waiting(ScheduledFuture<?> list) {}

    public static void showSoon(Player player) {
        if (WAITING.get(player) == null) {
            WAITING.attach(
                    player,
                    new Waiting(WorldPartition.loop()
                            .schedule(() -> show(player), UNTIL_SHOWN_MILLIS, TimeUnit.MILLISECONDS)));
        }
    }

    /** The player leaves the game. */
    public static void forget(Player player) {
        final Waiting waiting = WAITING.get(player);
        if (waiting != null) {
            waiting.list().cancel(false);
            WAITING.detach(player);
        }
    }

    private static void show(Player player) {
        final boolean isClanHeldBack =
                (player.getClan() != null) && (player.getClan().getReputationScore() < 0);
        final boolean isShaped = Shapes.isTransformed(player) || Shapes.isInStance(player);
        final List<ShownSkill> shown = new ArrayList<>();
        for (Skill skill : player.getAllSkills()) {
            if (isShaped && !skill.isPassive() && !isOfTheShape(player, skill.getId())) {
                continue;
            }
            shown.add(ShownSkill.builder()
                    .id(skill.getDisplayId())
                    .level(skill.getDisplayLevel())
                    .passive(skill.isPassive())
                    .disabled(isClanHeldBack && skill.isClanSkill())
                    .enchantable(isEnchantable(skill))
                    .build());
        }
        player.getPort().emit(new SkillsShown(shown));
        WAITING.detach(player);
    }

    private static boolean isEnchantable(Skill skill) {
        if (!SkillData.getInstance().isEnchantable(skill.getId())) {
            return false;
        }
        final EnchantSkillLearn enchant =
                EnchantSkillGroupsData.getInstance().getSkillEnchantmentBySkillId(skill.getId());
        return (enchant != null) && (skill.getLevel() >= enchant.getBaseLevel());
    }

    /** Whether a transformation that knows only its own skills knows this one. */
    public static boolean isOfTheShape(Player player, int skillId) {
        return (Skills.levelFrom(player, SkillSource.TRANSFORMATION, skillId) > 0)
                || (Skills.levelFrom(player, SkillSource.CURSED_WEAPON, skillId) > 0);
    }
}
