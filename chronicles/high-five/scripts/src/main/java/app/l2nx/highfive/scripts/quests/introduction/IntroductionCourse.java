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
package app.l2nx.highfive.scripts.quests.introduction;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the quests in which Keucereus sends a player with a letter of introduction to one of the Seeds. */
@Component
@RequiredArgsConstructor
public class IntroductionCourse {
    private static final int KEUCEREUS = 32548;

    private static final int MIN_LEVEL = 75;

    private static final int DELIVER_THE_LETTER = 1;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Introduction introduction) {
        final QuestRegistration quest =
                quests.define(on, introduction.questId()).items(introduction.letter());

        quest.start(KEUCEREUS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32548-00.html")
                .offer("32548-01.htm")
                .pages("32548-02.htm", "32548-03.html", "32548-04.htm")
                .accept("32548-05.html", click -> handOverLetter(click, introduction));
        quest.talk(KEUCEREUS).atStep(DELIVER_THE_LETTER).open("32548-06.html");
        quest.talkAfterwards(KEUCEREUS).open("32548-0a.html");

        quest.talk(introduction.receiver()).atStep(DELIVER_THE_LETTER).run(talk -> reward(talk, introduction));
        quest.talkAfterwards(introduction.receiver()).open(introduction.completedPage());
    }

    private void handOverLetter(QuestClick click, Introduction introduction) {
        items.give(click.player(), introduction.letter(), 1);
        click.open("32548-05.html");
    }

    private void reward(QuestTalk talk, Introduction introduction) {
        items.rewardAdena(talk.player(), introduction.adena());
        quests.rewardExperience(talk.player(), introduction.exp(), introduction.sp());
        talk.progress().finish();
        talk.open(introduction.rewardPage());
    }
}
