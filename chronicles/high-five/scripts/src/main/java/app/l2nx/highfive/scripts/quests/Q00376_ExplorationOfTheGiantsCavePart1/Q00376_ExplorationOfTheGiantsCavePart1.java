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
package app.l2nx.highfive.scripts.quests.Q00376_ExplorationOfTheGiantsCavePart1;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Exploration of the Giants' Cave Part 1 (376)<br>
 * Original Jython script by Gnacik.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00376_ExplorationOfTheGiantsCavePart1 implements Script {
    // NPC
    private static final int SOBLING = 31147;

    // Items
    private static final int ANCIENT_PARCHMENT = 14841;
    private static final int BOOK1 = 14836;
    private static final int BOOK2 = 14837;
    private static final int BOOK3 = 14838;
    private static final int BOOK4 = 14839;
    private static final int BOOK5 = 14840;

    // Misc
    private static final int MIN_LEVEL = 79;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_PARCHMENT = Map.of(
            22670, 0.314, // const_lord
            22671, 0.302, // const_gaurdian
            22672, 0.300, // const_seer
            22673, 0.258, // hirokai
            22674, 0.248, // imagro
            22675, 0.264, // palite
            22676, 0.258, // hamrit
            22677, 0.266); // kranout

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 376).items(ANCIENT_PARCHMENT);

        quest.start(SOBLING)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31147-00.html")
                .offer("31147-01.htm")
                .accept("31147-02.htm");
        quest.talk(SOBLING).atStep(COLLECT).run(this::greet);
        quest.link(SOBLING, "31147-04.html", "31147-cont.html").atStep(COLLECT).open();
        quest.link(SOBLING, "31147-quit.html").atStep(COLLECT).run(this::leave);

        CHANCES_OF_A_PARCHMENT.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void greet(QuestTalk talk) {
        final boolean hasTheBooks = items.hasAll(talk.player(), BOOK1, BOOK2, BOOK3, BOOK4, BOOK5);
        talk.open(hasTheBooks ? "31147-03.html" : "31147-02a.html");
    }

    private void leave(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31147-quit.html");
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), ANCIENT_PARCHMENT, 1, 0, chance);
    }
}
