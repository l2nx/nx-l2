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
package app.l2nx.highfive.scripts.quests.Q00018_MeetingWithTheGoldenRam;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Meeting With The Golden Ram (18)<br>
 * Original jython script by disKret.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00018_MeetingWithTheGoldenRam implements Script {
    // NPCs
    private static final int DONAL = 31314;
    private static final int DAISY = 31315;
    private static final int ABERCROMBIE = 31555;

    // Item
    private static final int BOX = 7245;

    // Misc
    private static final int MIN_LEVEL = 66;

    private static final int RECEIVE_THE_CARGO = 1;
    private static final int GO_TO_THE_SWAMP = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 18).items(BOX);

        quest.start(DONAL)
                .offer("31314-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31314-02.html")
                .accept("31314-03.html");
        quest.talk(DONAL).atStep(RECEIVE_THE_CARGO, GO_TO_THE_SWAMP).open("31314-04.html");

        quest.talk(DAISY).atStep(RECEIVE_THE_CARGO).open("31315-01.html");
        quest.talk(DAISY).atStep(GO_TO_THE_SWAMP).open("31315-03.html");
        quest.link(DAISY, "31315-02.html").atStep(RECEIVE_THE_CARGO).run(this::handOverTheBox);

        quest.talk(ABERCROMBIE).atStep(GO_TO_THE_SWAMP).run(this::receive);
        quest.link(ABERCROMBIE, "31555-02.html").atStep(GO_TO_THE_SWAMP).run(this::reward);
    }

    private void handOverTheBox(QuestClick click) {
        click.progress().advanceTo(GO_TO_THE_SWAMP);
        items.give(click.player(), BOX, 1);
        click.open("31315-02.html");
    }

    private void receive(QuestTalk talk) {
        if (items.has(talk.player(), BOX)) {
            talk.open("31555-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), BOX)) {
            items.rewardAdena(click.player(), 40000);
            quests.rewardExperience(click.player(), 126668, 11731);
            click.progress().finish();
        }
        click.open("31555-02.html");
    }
}
