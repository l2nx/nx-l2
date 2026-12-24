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
package app.l2nx.highfive.scripts.quests.Q00017_LightAndDarkness;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00015_SweetWhispers.Q00015_SweetWhispers;
import lombok.RequiredArgsConstructor;

/**
 * Light And Darkness (17)<br>
 * Original jython script by disKret, Skeleton & DrLecter.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00017_LightAndDarkness implements Script {
    // NPCs
    private static final int HIERARCH = 31517;
    // In the order in which the blood is sprinkled: the first at the first step.
    private static final int[] SAINT_ALTARS = {31508, 31509, 31510, 31511};

    // Item
    private static final int BLOOD_OF_SAINT = 7168;

    // Misc
    private static final int MIN_LEVEL = 61;

    private static final int FIRST_ALTAR = 1;
    private static final int RETURN = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 17).items(BLOOD_OF_SAINT);

        quest.start(HIERARCH)
                .requires(
                        player -> quests.of(player, Q00015_SweetWhispers.class).isCompleted(), "31517-06.html")
                .offer("31517-00.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31517-02a.html")
                .pages("31517-01.htm")
                .accept("31517-02.html", this::handOverTheBlood);
        quest.talk(HIERARCH).atStep(RETURN).run(this::reward);

        for (int i = 0; i < SAINT_ALTARS.length; i++) {
            final int step = FIRST_ALTAR + i;
            final int altarsLeft = SAINT_ALTARS.length - i;
            quest.talk(HIERARCH).atStep(step).run(talk -> showProgress(talk, altarsLeft));
            registerAltar(quest, SAINT_ALTARS[i], step);
        }
    }

    private void registerAltar(QuestRegistration quest, int altar, int step) {
        quest.talk(altar)
                .atStep(step)
                .run(talk -> talk.open(altar + (items.has(talk.player(), BLOOD_OF_SAINT) ? "-00.html" : "-02.html")));
        for (int later = step + 1; later <= RETURN; later++) {
            quest.talk(altar).atStep(later).open(altar + "-03.html");
        }
        quest.link(altar, altar + "-02.html").atStep(step).run(click -> sprinkle(click, altar, step + 1));
    }

    private void handOverTheBlood(QuestClick click) {
        items.give(click.player(), BLOOD_OF_SAINT, SAINT_ALTARS.length);
        click.open("31517-02.html");
    }

    private void sprinkle(QuestClick click, int altar, int nextStep) {
        if (!items.take(click.player(), BLOOD_OF_SAINT, 1)) {
            click.open(altar + "-02.html");
            return;
        }

        click.progress().advanceTo(nextStep);
        click.open(altar + "-01.html");
    }

    private void showProgress(QuestTalk talk, int altarsLeft) {
        if (items.count(talk.player(), BLOOD_OF_SAINT) >= altarsLeft) {
            talk.open("31517-04.html");
            return;
        }

        // He casts out who has lost the blood. They may ask for the task again.
        talk.progress().drop();
        talk.open("31517-05.html");
    }

    private void reward(QuestTalk talk) {
        quests.rewardExperience(talk.player(), 697040, 54887);
        talk.progress().finish();
        talk.open("31517-03.html");
    }
}
