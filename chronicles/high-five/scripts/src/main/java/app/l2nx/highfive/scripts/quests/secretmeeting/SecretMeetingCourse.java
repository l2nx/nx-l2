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
package app.l2nx.highfive.scripts.quests.secretmeeting;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the secret meetings with the enemy tribes take. */
@Component
@RequiredArgsConstructor
public class SecretMeetingCourse {
    private static final int CADMON = 31296;
    private static final int MIN_LEVEL = 74;

    private static final int MEET_THE_TRADER = 1;
    private static final int MEET_THE_MESSENGER = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, SecretMeeting meeting) {
        final QuestRegistration quest = quests.define(on, meeting.questId()).items(meeting.box());

        quest.start(CADMON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31296-02.html")
                .offer("31296-01.htm")
                .accept("31296-03.html");
        quest.talk(CADMON).atStep(MEET_THE_TRADER).open("31296-04.html");

        final int trader = meeting.trader();
        quest.talk(trader).atStep(MEET_THE_TRADER).open(trader + "-01.html");
        quest.talk(trader).atStep(MEET_THE_MESSENGER).open(trader + "-03.html");
        quest.link(trader, trader + "-02.html").atStep(MEET_THE_TRADER).run(click -> handOverTheBox(click, meeting));

        final int messenger = meeting.messenger();
        quest.talk(messenger).atStep(MEET_THE_MESSENGER).open(messenger + "-01.html");
        quest.link(messenger, messenger + "-02.html").atStep(MEET_THE_MESSENGER).run(click -> deliver(click, meeting));
    }

    private void handOverTheBox(QuestClick click, SecretMeeting meeting) {
        click.progress().advanceTo(MEET_THE_MESSENGER);
        items.give(click.player(), meeting.box(), 1);
        click.open(meeting.trader() + "-02.html");
    }

    private void deliver(QuestClick click, SecretMeeting meeting) {
        if (!items.has(click.player(), meeting.box())) {
            click.open(meeting.messenger() + "-03.html");
            return;
        }

        quests.rewardExperience(click.player(), 233125, 18142);
        click.progress().finish();
        click.open(meeting.messenger() + "-02.html");
    }
}
