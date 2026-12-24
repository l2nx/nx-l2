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
package app.l2nx.highfive.scripts.quests.Q10282_ToTheSeedOfAnnihilation;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * To the Seed of Annihilation (10282)<br>
 * Original Jython script by Gnacik 2010-08-13 Based on Freya PTS.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10282_ToTheSeedOfAnnihilation implements Script {
    // NPCs
    private static final int KBALDIR = 32733;
    private static final int KLEMIS = 32734;

    // Item
    private static final int SOA_ORDERS = 15512;

    // Misc
    private static final int MIN_LEVEL = 84;

    private static final int DELIVER_THE_ORDERS = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10282).items(SOA_ORDERS);

        quest.start(KBALDIR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32733-00.htm")
                .offer("32733-01.htm")
                .pages("32733-02.htm", "32733-03.htm", "32733-04.htm", "32733-05.htm", "32733-06.htm")
                .accept("32733-07.htm", this::handOverOrders);
        quest.talk(KBALDIR).atStep(DELIVER_THE_ORDERS).open("32733-08.htm");
        quest.talkAfterwards(KBALDIR).open("32733-09.htm");

        quest.talk(KLEMIS).atStep(DELIVER_THE_ORDERS).open("32734-01.htm");
        quest.link(KLEMIS, "32734-02.htm").atStep(DELIVER_THE_ORDERS).run(this::reward);
        quest.talkAfterwards(KLEMIS).open("32734-03.htm");
    }

    private void handOverOrders(QuestClick click) {
        items.give(click.player(), SOA_ORDERS, 1);
        click.open("32733-07.htm");
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 212182);
        quests.rewardExperience(click.player(), 1148480, 99110);
        click.progress().finish();
        click.open("32734-02.htm");
    }
}
