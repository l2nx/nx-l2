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
package app.l2nx.highfive.scripts.quests.Q00112_WalkOfFate;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Walk of Fate (112)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00112_WalkOfFate implements Script {
    // NPCs
    private static final int LIVINA = 30572;
    private static final int KARUDA = 32017;

    // Item
    private static final int SCROLL_ENCHANT_ARMOR_D_GRADE = 956;

    // Misc
    private static final int MIN_LEVEL = 20;

    private static final int MEET_KARUDA = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 112);

        quest.start(LIVINA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30572-03.html")
                .offer("30572-01.htm")
                .accept("30572-04.htm");
        quest.talk(LIVINA).atStep(MEET_KARUDA).open("30572-05.html");
        quest.talk(KARUDA).atStep(MEET_KARUDA).open("32017-01.html");
        quest.link(KARUDA, "32017-02.html").atStep(MEET_KARUDA).run(this::reward);
    }

    private void reward(QuestClick click) {
        if (click.player().getLevel() < MIN_LEVEL) {
            return;
        }

        items.rewardAdena(click.player(), 22308);
        quests.rewardExperience(click.player(), 112876, 5774);
        items.give(click.player(), SCROLL_ENCHANT_ARMOR_D_GRADE, 1);
        click.progress().finish();
        click.open("32017-02.html");
    }
}
