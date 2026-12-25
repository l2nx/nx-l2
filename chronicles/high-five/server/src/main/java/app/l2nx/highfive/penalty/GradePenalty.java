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
package app.l2nx.highfive.penalty;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.ArrayList;
import java.util.List;

/** Who wears what is above their grade is worse at it: the more grades above, the worse. */
public final class GradePenalty {
    private static final ComponentKey<Eased> EASED = ComponentKey.of(Eased.class);
    private static final int WORST = 4;

    private GradePenalty() {}

    private record Eased(int grades) {}

    /** So many grades above the own one are free, until {@link #endEase}. */
    public static void ease(Player player, int grades) {
        EASED.attach(player, new Eased(grades));
    }

    public static void endEase(Player player) {
        EASED.detach(player);
    }

    /** What is worn, or the own grade, has changed. */
    public static void refresh(Player player) {
        if (!GameSettings.GRADE_PENALTY.get().enabled()) {
            return;
        }

        final Eased eased = EASED.get(player);
        final int free = player.getExpertiseLevel() + (eased == null ? 0 : eased.grades());
        int weapon = 0;
        int armour = 0;
        for (int slot = 0; slot < Inventory.PAPERDOLL_TOTALSLOTS; slot++) {
            final Item item = player.getInventory().getPaperdollItem(slot);
            if ((item == null)
                    || (item.getItemType() == EtcItemType.ARROW)
                    || (item.getItemType() == EtcItemType.BOLT)) {
                continue;
            }
            final int grade = item.getTemplate().getCrystalType().getLevel();
            if (item.isWeapon()) {
                weapon = Math.max(weapon, grade);
            } else {
                armour = Math.max(armour, grade);
            }
        }

        final List<Skill> penalties = new ArrayList<>(2);
        add(penalties, CommonSkill.WEAPON_GRADE_PENALTY, weapon - free);
        add(penalties, CommonSkill.ARMOR_GRADE_PENALTY, armour - free);
        if (Skills.grant(player, SkillSource.GRADE_PENALTY, penalties)) {
            SkillList.showSoon(player);
            player.showStatusIcons();
        }
    }

    private static void add(List<Skill> penalties, CommonSkill penalty, int gradesAbove) {
        if (gradesAbove > 0) {
            penalties.add(SkillData.getInstance().getSkill(penalty.getId(), Math.min(gradesAbove, WORST)));
        }
    }
}
