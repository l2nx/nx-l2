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
package app.l2nx.highfive.scripts.quests.Q00016_TheComingDarkness;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00017_LightAndDarkness.Q00017_LightAndDarkness;
import lombok.RequiredArgsConstructor;

/**
 * The Coming Darkness (16)<br>
 * Original jython script by disKret.<br>
 * TODO: Zoey76: This quest is still not retail like, Altars AI is incomplete.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00016_TheComingDarkness implements Script {
    // NPCs
    private static final int HIERARCH = 31517;
    // In the order in which their seals are broken: the first at the first step.
    private static final int[] EVIL_ALTARS = {31512, 31513, 31514, 31515, 31516};

    // Item
    private static final int CRYSTAL_OF_SEAL = 7167;

    // Misc
    private static final int MIN_LEVEL = 62;

    private static final int BREAK_THE_FIRST_SEAL = 1;
    private static final int BREAK_THE_SECOND_SEAL = 2;
    private static final int BREAK_THE_THIRD_SEAL = 3;
    private static final int BREAK_THE_FOURTH_SEAL = 4;
    private static final int BREAK_THE_FIFTH_SEAL = 5;
    private static final int RETURN = 6;

    private static final String FINISH_THE_OTHER_QUEST = "31517-04.html";

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 16).items(CRYSTAL_OF_SEAL);

        quest.start(HIERARCH)
                .requires(player -> !isInTheOtherQuest(player), FINISH_THE_OTHER_QUEST)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31517-05.html")
                .offer("31517-00.htm")
                .pages("31517-01.htm")
                .accept("31517-02.htm", this::handOverTheCrystals);
        quest.talk(HIERARCH)
                .atStep(
                        BREAK_THE_FIRST_SEAL,
                        BREAK_THE_SECOND_SEAL,
                        BREAK_THE_THIRD_SEAL,
                        BREAK_THE_FOURTH_SEAL,
                        BREAK_THE_FIFTH_SEAL)
                .run(talk -> openUnlessInTheOtherQuest(talk, "31517-02a.html"));
        quest.talk(HIERARCH).atStep(RETURN).run(this::reward);
        quest.talkAfterwards(HIERARCH, this::isInTheOtherQuest).open(FINISH_THE_OTHER_QUEST);

        for (int i = 0; i < EVIL_ALTARS.length; i++) {
            registerAltar(quest, EVIL_ALTARS[i], BREAK_THE_FIRST_SEAL + i);
        }
    }

    private void registerAltar(QuestRegistration quest, int altar, int seal) {
        quest.talk(altar)
                .atStep(
                        BREAK_THE_FIRST_SEAL,
                        BREAK_THE_SECOND_SEAL,
                        BREAK_THE_THIRD_SEAL,
                        BREAK_THE_FOURTH_SEAL,
                        BREAK_THE_FIFTH_SEAL,
                        RETURN)
                .run(talk -> openUnlessInTheOtherQuest(
                        talk, altar + (talk.progress().isAtStep(seal) ? "-00.html" : "-01.html")));
        quest.talkAfterwards(altar, this::isInTheOtherQuest).open(FINISH_THE_OTHER_QUEST);
        quest.link(altar, altar + "-01.html").atStep(seal).run(click -> breakTheSeal(click, altar, seal + 1));
    }

    private boolean isInTheOtherQuest(Player player) {
        return quests.of(player, Q00017_LightAndDarkness.class).isStarted();
    }

    private void openUnlessInTheOtherQuest(QuestTalk talk, String page) {
        talk.open(isInTheOtherQuest(talk.player()) ? FINISH_THE_OTHER_QUEST : page);
    }

    private void handOverTheCrystals(QuestClick click) {
        items.give(click.player(), CRYSTAL_OF_SEAL, 5);
        click.open("31517-02.htm");
    }

    private void breakTheSeal(QuestClick click, int altar, int nextStep) {
        if (items.take(click.player(), CRYSTAL_OF_SEAL, 1)) {
            click.progress().advanceTo(nextStep);
        }
        click.open(altar + "-01.html");
    }

    private void reward(QuestTalk talk) {
        if (isInTheOtherQuest(talk.player())) {
            talk.open(FINISH_THE_OTHER_QUEST);
            return;
        }

        quests.rewardExperience(talk.player(), 865187, 69172);
        talk.progress().finish();
        talk.open("31517-03.html");
    }
}
