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
package app.l2nx.highfive.scripts.quests.Q00031_SecretBuriedInTheSwamp;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Secret Buried in the Swamp (31)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00031_SecretBuriedInTheSwamp implements Script {
    // NPCs
    private static final int ABERCROMBIE = 31555;
    private static final int CORPSE_OF_DWARF = 31665;
    /** In the order they are visited. */
    private static final List<Integer> MONUMENTS = List.of(31661, 31662, 31663, 31664);

    // Items
    private static final int KRORINS_JOURNAL = 7252;

    // Misc
    private static final int MIN_LEVEL = 66;

    private static final int FIND_KRORIN = 1;
    private static final int TAKE_THE_JOURNAL = 2;
    private static final int FIND_FIRST_MONUMENT = 3;
    private static final int RETURN_TO_ABERCROMBIE = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 31).items(KRORINS_JOURNAL);

        quest.start(ABERCROMBIE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31555-03.htm")
                .offer("31555-01.htm")
                .accept("31555-02.html");
        quest.talk(ABERCROMBIE).atStep(FIND_KRORIN).open("31555-02.html");
        quest.talk(ABERCROMBIE).atStep(TAKE_THE_JOURNAL).run(this::askForTheJournal);
        quest.talk(ABERCROMBIE).atStep(FIND_FIRST_MONUMENT).open("31555-06.html");
        quest.talk(ABERCROMBIE).atStep(RETURN_TO_ABERCROMBIE).open("31555-07.html");
        quest.link(ABERCROMBIE, "31555-05.html").atStep(TAKE_THE_JOURNAL).run(this::handOverTheJournal);
        quest.link(ABERCROMBIE, "31555-08.html").atStep(RETURN_TO_ABERCROMBIE).run(this::reward);

        quest.talk(CORPSE_OF_DWARF).atStep(FIND_KRORIN).open("31665-01.html");
        quest.talk(CORPSE_OF_DWARF).atStep(TAKE_THE_JOURNAL).open("31665-03.html");
        quest.giveAgain(items, CORPSE_OF_DWARF, KRORINS_JOURNAL, TAKE_THE_JOURNAL);
        quest.link(CORPSE_OF_DWARF, "31665-02.html").atStep(FIND_KRORIN).run(this::takeTheJournal);

        for (int index = 0; index < MONUMENTS.size(); index++) {
            registerMonument(quest, MONUMENTS.get(index), FIND_FIRST_MONUMENT + index);
        }
    }

    private void registerMonument(QuestRegistration quest, int monument, int step) {
        final String examined = monument + "-02.html";
        quest.talk(monument).atStep(step).open(monument + "-01.html");
        quest.talk(monument).atStep(step + 1).open(monument + "-03.html");
        quest.link(monument, examined).atStep(step).run(click -> {
            click.progress().advanceTo(step + 1);
            click.open(examined);
        });
    }

    private void askForTheJournal(QuestTalk talk) {
        if (items.has(talk.player(), KRORINS_JOURNAL)) {
            talk.open("31555-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheJournal(QuestClick click) {
        click.progress().advanceTo(TAKE_THE_JOURNAL);
        items.give(click.player(), KRORINS_JOURNAL, 1);
        click.open("31665-02.html");
    }

    private void handOverTheJournal(QuestClick click) {
        if (!items.has(click.player(), KRORINS_JOURNAL)) {
            return;
        }

        items.takeAll(click.player(), KRORINS_JOURNAL);
        click.progress().advanceTo(FIND_FIRST_MONUMENT);
        click.open("31555-05.html");
    }

    private void reward(QuestClick click) {
        quests.rewardExperience(click.player(), 490000, 45880);
        items.rewardAdena(click.player(), 120000);
        click.progress().finish();
        click.open("31555-08.html");
    }
}
