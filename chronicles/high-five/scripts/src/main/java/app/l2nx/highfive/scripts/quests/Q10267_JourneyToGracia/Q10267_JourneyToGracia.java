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
package app.l2nx.highfive.scripts.quests.Q10267_JourneyToGracia;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Journey To Gracia (10267)<br>
 * Original Jython script by Kerberos.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10267_JourneyToGracia implements Script {
    // NPCs
    private static final int ORVEN = 30857;
    private static final int KEUCEREUS = 32548;
    private static final int PAPIKU = 32564;

    // Item
    private static final int LETTER = 13810;

    // Misc
    private static final int MIN_LEVEL = 75;

    private static final int LEAVE_FOR_GRACIA = 1;
    private static final int ABOARD_AN_AIRSHIP = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10267).items(LETTER);

        quest.start(ORVEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30857-00.html")
                .offer("30857-01.htm")
                .pages("30857-02.htm", "30857-03.htm", "30857-04.html", "30857-05.htm")
                .accept("30857-06.html", this::handOverLetter);
        quest.talk(ORVEN).atStep(LEAVE_FOR_GRACIA, ABOARD_AN_AIRSHIP).open("30857-07.html");
        quest.talkAfterwards(ORVEN).open("30857-0a.html");

        quest.talk(PAPIKU).atStep(LEAVE_FOR_GRACIA).open("32564-01.html");
        quest.link(PAPIKU, "32564-02.html").atStep(LEAVE_FOR_GRACIA).run(this::sendAboard);
        quest.talk(PAPIKU).atStep(ABOARD_AN_AIRSHIP).open("32564-03.html");

        quest.talk(KEUCEREUS).atStep(ABOARD_AN_AIRSHIP).open("32548-01.html");
        quest.link(KEUCEREUS, "32548-02.html").atStep(ABOARD_AN_AIRSHIP).run(this::reward);
        quest.talkAfterwards(KEUCEREUS).open("32548-03.html");
    }

    private void handOverLetter(QuestClick click) {
        items.give(click.player(), LETTER, 1);
        click.open("30857-06.html");
    }

    private void sendAboard(QuestClick click) {
        click.progress().advanceTo(ABOARD_AN_AIRSHIP);
        click.open("32564-02.html");
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 92500);
        quests.rewardExperience(click.player(), 75480, 7570);
        click.progress().finish();
        click.open("32548-02.html");
    }
}
