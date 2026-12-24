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
package app.l2nx.highfive.scripts.quests.Q00338_AlligatorHunter;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Alligator Hunter (338)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00338_AlligatorHunter implements Script {
    // NPC
    private static final int ENVERUN = 30892;

    // Monster
    private static final int ALLIGATOR = 20135;

    // Item
    private static final int ALLIGATOR_LEATHER = 4337;

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final double SECOND_CHANCE = 0.19;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 338).items(ALLIGATOR_LEATHER);

        quest.start(ENVERUN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30892-01.htm")
                .offer("30892-02.htm")
                .accept("30892-03.htm");
        quest.talk(ENVERUN).atStep(COLLECT).open("30892-04.html");
        quest.link(ENVERUN, "30892-06.html").atAnyStep().run(this::sell);
        quest.link(ENVERUN, "30892-07.html", "30892-08.html", "30892-09.html")
                .atAnyStep()
                .open();
        quest.link(ENVERUN, "30892-10.html").atAnyStep().run(this::quit);

        quest.kill(ALLIGATOR).atAnyStep().byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        // The second leather comes without a sound of its own: a kill is heard once.
        items.collect(kill.player(), kill.npc(), ALLIGATOR_LEATHER, 1, 1, NO_LIMIT, SECOND_CHANCE, false);
        items.collect(kill.player(), kill.npc(), ALLIGATOR_LEATHER, 1, NO_LIMIT);
    }

    private void sell(QuestClick click) {
        final long leathers = items.count(click.player(), ALLIGATOR_LEATHER);
        if (leathers == 0) {
            click.open("30892-05.html");
            return;
        }

        final int bonus = leathers >= 10 ? 3430 : 0;
        items.rewardAdena(click.player(), bonus + (60 * leathers));
        items.takeAll(click.player(), ALLIGATOR_LEATHER);
        click.open("30892-06.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30892-10.html");
    }
}
