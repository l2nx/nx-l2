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
package app.l2nx.highfive.scripts.quests.Q00377_ExplorationOfTheGiantsCavePart2;

import app.l2nx.highfive.clock.ClockBridge;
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
 * Exploration of the Giants' Cave Part 2 (377)<br>
 * Original Jython script by Gnacik.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00377_ExplorationOfTheGiantsCavePart2 implements Script {
    // NPCs
    private static final int SOBLING = 31147;
    /** Settles the quests of hunting grounds that have changed, for who still has one. */
    private static final int NEWS_INFORMER = 32648;

    // Items
    private static final int TITAN_ANCIENT_BOOK = 14847;
    private static final int BOOK1 = 14842;
    private static final int BOOK2 = 14843;
    private static final int BOOK3 = 14844;
    private static final int BOOK4 = 14845;
    private static final int BOOK5 = 14846;

    // Monsters that always drop books, and how often in a thousand they drop three instead of two
    private static final Map<Integer, Integer> PERMILLE_OF_THREE_BOOKS = Map.of(
            22660, 366, // Lesser Giant
            22661, 424, // Lesser Giant Soldier
            22662, 304, // Lesser Giant Shooter
            22663, 304, // Lesser Giant Scout
            22664, 354, // Lesser Giant Mage
            22665, 324); // Lesser Giant Elder

    // Monsters that may drop one book
    private static final Map<Integer, Double> CHANCES = Map.of(
            22666, 0.276, // Barif
            22667, 0.284, // Barif's Pet
            22668, 0.240, // Gamlin
            22669, 0.240); // Leogul

    // Misc
    private static final int MIN_LEVEL = 79;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 377).items(TITAN_ANCIENT_BOOK);

        quest.start(SOBLING)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31147-00.html")
                .offer("31147-01.htm")
                .accept("31147-02.htm");
        for (int npc : new int[] {SOBLING, NEWS_INFORMER}) {
            quest.talk(npc).atAnyStep().run(this::talkAboutTheBooks);
            quest.link(npc, "31147-04.html", "31147-cont.html").atAnyStep().open();
            quest.link(npc, "31147-quit.html").atAnyStep().run(this::quit);
        }

        PERMILLE_OF_THREE_BOOKS.forEach((monster, permille) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collectBooks(kill, permille)));
        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collectABook(kill, chance)));
    }

    private void talkAboutTheBooks(QuestTalk talk) {
        talk.open(items.hasAll(talk.player(), BOOK1, BOOK2, BOOK3, BOOK4, BOOK5) ? "31147-03.html" : "31147-02a.html");
    }

    private void collectBooks(QuestKill kill, int permilleOfThree) {
        final int count = ClockBridge.random().nextInt(1000) < permilleOfThree ? 3 : 2;
        items.collect(kill.player(), kill.npc(), TITAN_ANCIENT_BOOK, count, NO_LIMIT);
    }

    private void collectABook(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), TITAN_ANCIENT_BOOK, 1, NO_LIMIT, chance);
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31147-quit.html");
    }
}
