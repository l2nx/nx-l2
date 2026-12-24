/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00362_BardsMandolin;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Bard's Mandolin (362)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00362_BardsMandolin implements Script {
    // NPCs
    private static final int WOODROW = 30837;
    private static final int NANARIN = 30956;
    private static final int SWAN = 30957;
    private static final int GALION = 30958;

    // Items
    private static final int SWANS_FLUTE = 4316;
    private static final int SWANS_LETTER = 4317;
    private static final int THEME_OF_JOURNEY = 4410;

    // Misc
    private static final int MIN_LEVEL = 15;

    private static final int ASK_FOR_THE_FLUTE = 1;
    private static final int FETCH_THE_FLUTE = 2;
    private static final int SHOW_THE_FLUTE = 3;
    private static final int DELIVER_FLUTE_AND_LETTER = 4;
    private static final int TELL_HER_ANSWER = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 362).items(SWANS_FLUTE, SWANS_LETTER);

        quest.start(SWAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30957-03.html")
                .offer("30957-01.htm")
                .accept("30957-02.htm");
        quest.talk(SWAN).atStep(ASK_FOR_THE_FLUTE, FETCH_THE_FLUTE).open("30957-04.html");
        quest.talk(SWAN).atStep(SHOW_THE_FLUTE).run(this::receiveLetter);
        quest.talk(SWAN).atStep(DELIVER_FLUTE_AND_LETTER).open("30957-05.html");
        quest.giveAgain(items, SWAN, SWANS_LETTER, DELIVER_FLUTE_AND_LETTER);
        quest.talk(SWAN).atStep(TELL_HER_ANSWER).open("30957-06.html");
        quest.link(SWAN, "30957-07.html").atStep(TELL_HER_ANSWER).run(click -> reward(click, "30957-07.html"));
        quest.link(SWAN, "30957-08.html").atStep(TELL_HER_ANSWER).run(click -> reward(click, "30957-08.html"));

        quest.talk(WOODROW).atStep(ASK_FOR_THE_FLUTE).run(talk -> {
            talk.progress().advanceTo(FETCH_THE_FLUTE);
            talk.open("30837-01.html");
        });
        quest.talk(WOODROW).atStep(FETCH_THE_FLUTE).open("30837-02.html");
        quest.talk(WOODROW)
                .atStep(SHOW_THE_FLUTE, DELIVER_FLUTE_AND_LETTER, TELL_HER_ANSWER)
                .open("30837-03.html");

        quest.talk(GALION).atStep(FETCH_THE_FLUTE).run(talk -> {
            talk.progress().advanceTo(SHOW_THE_FLUTE);
            items.give(talk.player(), SWANS_FLUTE, 1);
            talk.open("30958-01.html");
        });
        quest.talk(GALION)
                .atStep(SHOW_THE_FLUTE, DELIVER_FLUTE_AND_LETTER, TELL_HER_ANSWER)
                .open("30958-02.html");
        quest.giveAgain(items, GALION, SWANS_FLUTE, SHOW_THE_FLUTE, DELIVER_FLUTE_AND_LETTER);

        quest.talk(NANARIN).atStep(DELIVER_FLUTE_AND_LETTER).run(this::deliver);
        quest.talk(NANARIN).atStep(TELL_HER_ANSWER).open("30956-02.html");
    }

    private void receiveLetter(QuestTalk talk) {
        talk.progress().advanceTo(DELIVER_FLUTE_AND_LETTER);
        items.give(talk.player(), SWANS_LETTER, 1);
        talk.open("30957-05.html");
    }

    private void deliver(QuestTalk talk) {
        if (!items.hasAll(talk.player(), SWANS_FLUTE, SWANS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().advanceTo(TELL_HER_ANSWER);
        items.takeAll(talk.player(), SWANS_FLUTE, SWANS_LETTER);
        talk.open("30956-01.html");
    }

    private void reward(QuestClick click, String page) {
        items.rewardAdena(click.player(), 10000);
        items.reward(click.player(), THEME_OF_JOURNEY, 1);
        click.progress().finishRepeatable();
        click.open(page);
    }
}
