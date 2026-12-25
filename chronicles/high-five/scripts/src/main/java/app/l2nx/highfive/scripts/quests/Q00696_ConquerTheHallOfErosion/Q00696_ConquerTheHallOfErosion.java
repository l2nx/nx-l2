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
package app.l2nx.highfive.scripts.quests.Q00696_ConquerTheHallOfErosion;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class Q00696_ConquerTheHallOfErosion implements Script {
    // NPC
    private static final int TEPIOS = 32603;

    // Items
    private static final int MARK_OF_KEUCEREUS_STAGE_1 = 13691;
    private static final int MARK_OF_KEUCEREUS_STAGE_2 = 13692;

    // Misc
    private static final int MIN_LEVEL = 75;

    // Step
    private static final int DEFEAT_COHEMENES = 1;

    /** Not 0 once Cohemenes is dead: HallOfErosionAttack writes it. */
    private static final QuestCounter COHEMENES = QuestCounter.named("cohemenes");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 696);

        quest.start(TEPIOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32603-00.html")
                .requires(this::hasAMark, "32603-05.html")
                .offer("32603-01.htm")
                .accept("32603-02.html");
        quest.talk(TEPIOS).atStep(DEFEAT_COHEMENES).run(this::talk);
    }

    private boolean hasAMark(Player player) {
        return items.has(player, MARK_OF_KEUCEREUS_STAGE_1) || items.has(player, MARK_OF_KEUCEREUS_STAGE_2);
    }

    private void talk(QuestTalk talk) {
        if (talk.progress().get(COHEMENES) == 0) {
            talk.open("32603-01a.html");
            return;
        }

        final Player player = talk.player();
        if (!items.has(player, MARK_OF_KEUCEREUS_STAGE_2)) {
            items.take(player, MARK_OF_KEUCEREUS_STAGE_1, 1);
            items.give(player, MARK_OF_KEUCEREUS_STAGE_2, 1);
        }
        talk.progress().finishRepeatable();
        talk.open("32603-04.html");
    }
}
