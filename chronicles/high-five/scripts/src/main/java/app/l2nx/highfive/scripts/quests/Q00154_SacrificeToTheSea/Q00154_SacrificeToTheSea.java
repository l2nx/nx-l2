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
package app.l2nx.highfive.scripts.quests.Q00154_SacrificeToTheSea;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Sacrifice to the Sea (154)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00154_SacrificeToTheSea implements Script {
    // NPCs
    private static final int ROCKSWELL = 30312;
    private static final int CRISTEL = 30051;
    private static final int ROLLFNAN = 30055;

    // Items
    private static final int FOX_FUR = 1032;
    private static final int FOX_FUR_YAM = 1033;
    private static final int MAIDEN_DOLL = 1034;

    // Monsters
    private static final int ELDER_KELTIR = 20544;
    private static final int YOUNG_KELTIR = 20545;
    private static final int KELTIR = 20481;

    // Reward
    private static final int MAGE_EARING = 113;

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int FURS = 10;
    private static final double CHANCE = 0.3;

    private static final int COLLECT = 1;
    private static final int SPIN_THE_YARN = 2;
    private static final int MAKE_THE_DOLL = 3;
    private static final int RETURN = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 154).items(FOX_FUR, FOX_FUR_YAM, MAIDEN_DOLL);

        quest.start(ROCKSWELL)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30312-02.htm")
                .offer("30312-01.htm")
                .accept("30312-03.htm");
        quest.talk(ROCKSWELL).atStep(COLLECT).open("30312-04.html");
        quest.talk(ROCKSWELL).atStep(SPIN_THE_YARN).open("30312-07.html");
        quest.talk(ROCKSWELL).atStep(MAKE_THE_DOLL).open("30312-05.html");
        quest.talk(ROCKSWELL).atStep(RETURN).run(this::reward);

        quest.talk(CRISTEL).atStep(COLLECT).open("30051-02.html");
        quest.talk(CRISTEL).atStep(SPIN_THE_YARN).run(this::spinTheYarn);
        quest.talk(CRISTEL).atStep(MAKE_THE_DOLL).open("30051-03.html");
        quest.talk(CRISTEL).atStep(RETURN).open("30051-04.html");

        quest.talk(ROLLFNAN).atStep(COLLECT, SPIN_THE_YARN).open("30055-03.html");
        quest.talk(ROLLFNAN).atStep(MAKE_THE_DOLL).run(this::makeTheDoll);
        quest.talk(ROLLFNAN).atStep(RETURN).open("30055-02.html");

        quest.kill(ELDER_KELTIR, YOUNG_KELTIR, KELTIR)
                .atStep(COLLECT)
                .byRandomMember()
                .run(this::collect);
    }

    private void spinTheYarn(QuestTalk talk) {
        items.takeAll(talk.player(), FOX_FUR);
        items.give(talk.player(), FOX_FUR_YAM, 1);
        talk.progress().advanceTo(MAKE_THE_DOLL);
        talk.open("30051-01.html");
    }

    private void makeTheDoll(QuestTalk talk) {
        items.takeAll(talk.player(), FOX_FUR_YAM);
        items.give(talk.player(), MAIDEN_DOLL, 1);
        talk.progress().advanceTo(RETURN);
        talk.open("30055-01.html");
    }

    private void reward(QuestTalk talk) {
        items.takeAll(talk.player(), MAIDEN_DOLL);
        items.reward(talk.player(), MAGE_EARING, 1);
        quests.rewardExperience(talk.player(), 0, 1000);
        talk.progress().finish();
        talk.open("30312-06.html");
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), FOX_FUR, 1, FURS, CHANCE)) {
            kill.progress().advanceQuietlyTo(SPIN_THE_YARN);
        }
    }
}
