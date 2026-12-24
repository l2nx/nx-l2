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
package app.l2nx.highfive.scripts.quests.Q00015_SweetWhispers;

import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Sweet Whisper (15)<br>
 * Original jython script by disKret.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00015_SweetWhispers implements Script {
    // NPCs
    private static final int VLADIMIR = 31302;
    private static final int HIERARCH = 31517;
    private static final int M_NECROMANCER = 31518;

    // Misc
    private static final int MIN_LEVEL = 60;

    private static final int MEET_THE_NECROMANCER = 1;
    private static final int MEET_THE_HIERARCH = 2;

    private final Quests quests;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 15);

        quest.start(VLADIMIR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31302-00a.html")
                .offer("31302-00.htm")
                .accept("31302-01.html");
        quest.talk(VLADIMIR).atStep(MEET_THE_NECROMANCER).open("31302-01a.html");

        quest.talk(M_NECROMANCER).atStep(MEET_THE_NECROMANCER).open("31518-00.html");
        quest.talk(M_NECROMANCER).atStep(MEET_THE_HIERARCH).open("31518-01a.html");
        quest.link(M_NECROMANCER, "31518-01.html").atStep(MEET_THE_NECROMANCER).run(this::sendToTheHierarch);

        quest.talk(HIERARCH).atStep(MEET_THE_HIERARCH).open("31517-00.html");
        quest.link(HIERARCH, "31517-01.html").atStep(MEET_THE_HIERARCH).run(this::reward);
    }

    private void sendToTheHierarch(QuestClick click) {
        click.progress().advanceQuietlyTo(MEET_THE_HIERARCH);
        click.open("31518-01.html");
    }

    private void reward(QuestClick click) {
        quests.rewardExperience(click.player(), 350531, 28204);
        click.progress().finish();
        click.open("31517-01.html");
    }
}
