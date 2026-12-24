/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00288_HandleWithCare;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Handle With Care (288)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00288_HandleWithCare implements Script {
    // NPC
    private static final int ANKUMI = 32741;

    // Items
    private static final int HIGH_GRADE_LIZARD_SCALE = 15497;
    private static final int MIDDLE_GRADE_LIZARD_SCALE = 15498;
    private static final int SCROLL_ENCHANT_WEAPON_S_GRADE = 959;
    private static final int SCROLL_ENCHANT_ARMOR_S_GRADE = 960;
    private static final int HOLY_CRYSTAL = 9557;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int SLAY_UGOROS = 1;
    // Seer Ugoros himself gives a scale and moves the quest here.
    private static final int RETURN_WITH_A_MIDDLE_SCALE = 2;
    private static final int RETURN_WITH_A_HIGH_SCALE = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 288).items(HIGH_GRADE_LIZARD_SCALE, MIDDLE_GRADE_LIZARD_SCALE);

        quest.start(ANKUMI)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32741-01.html")
                .offer("32741-02.htm")
                .pages("32741-03.htm")
                .accept("32741-04.html");
        quest.talk(ANKUMI).atStep(SLAY_UGOROS).open("32741-05.html");
        quest.talk(ANKUMI).atStep(RETURN_WITH_A_MIDDLE_SCALE).open("32741-06.html");
        quest.talk(ANKUMI).atStep(RETURN_WITH_A_HIGH_SCALE).open("32741-07.html");
        quest.link(ANKUMI, "32741-08.html").atStep(RETURN_WITH_A_MIDDLE_SCALE).run(this::payForAMiddleScale);
        quest.link(ANKUMI, "32741-08.html").atStep(RETURN_WITH_A_HIGH_SCALE).run(this::payForAHighScale);
    }

    private void payForAMiddleScale(QuestClick click) {
        if (items.take(click.player(), MIDDLE_GRADE_LIZARD_SCALE, 1)) {
            switch (ClockBridge.random().nextInt(10)) {
                case 0 -> items.give(click.player(), SCROLL_ENCHANT_WEAPON_S_GRADE, 1);
                case 1, 2, 3 -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 1);
                case 4, 5 -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 2);
                case 6 -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 3);
                case 7, 8 -> items.give(click.player(), HOLY_CRYSTAL, 1);
                default -> items.give(click.player(), HOLY_CRYSTAL, 2);
            }
            end(click);
        }
    }

    private void payForAHighScale(QuestClick click) {
        if (items.take(click.player(), HIGH_GRADE_LIZARD_SCALE, 1)) {
            items.give(click.player(), HOLY_CRYSTAL, 1);
            switch (ClockBridge.random().nextInt(10)) {
                case 0 -> items.give(click.player(), SCROLL_ENCHANT_WEAPON_S_GRADE, 1);
                case 1, 2, 3, 4 -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 1);
                case 5, 6, 7 -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 2);
                default -> items.give(click.player(), SCROLL_ENCHANT_ARMOR_S_GRADE, 3);
            }
            end(click);
        }
    }

    private static void end(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32741-08.html");
    }
}
