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
package app.l2nx.highfive.scripts.quests.Q00019_GoToThePastureland;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Go to the Pastureland (19)<br>
 * Original Jython script by disKret.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00019_GoToThePastureland implements Script {
    // NPCs
    private static final int VLADIMIR = 31302;
    private static final int TUNATUN = 31537;

    // Items
    private static final int VEAL = 15532;
    private static final int YOUNG_WILD_BEAST_MEAT = 7547;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int DELIVER_THE_MEAT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 19).items(VEAL, YOUNG_WILD_BEAST_MEAT);

        quest.start(VLADIMIR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31302-03.html")
                .offer("31302-01.htm")
                .accept("31302-02.htm", this::handOverTheVeal);
        quest.talk(VLADIMIR).atStep(DELIVER_THE_MEAT).open("31302-04.html");
        quest.talk(TUNATUN).atStep(DELIVER_THE_MEAT).open("31537-01.html");
        quest.link(TUNATUN, "31537-02.html").atStep(DELIVER_THE_MEAT).run(this::reward);
    }

    private void handOverTheVeal(QuestClick click) {
        items.give(click.player(), VEAL, 1);
        click.open("31302-02.htm");
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), YOUNG_WILD_BEAST_MEAT)) {
            items.rewardAdena(click.player(), 50000);
            quests.rewardExperience(click.player(), 136766, 12688);
        } else if (items.has(click.player(), VEAL)) {
            items.rewardAdena(click.player(), 147200);
            quests.rewardExperience(click.player(), 385040, 75250);
        } else {
            click.open("31537-03.html");
            return;
        }

        click.progress().finish();
        click.open("31537-02.html");
    }
}
