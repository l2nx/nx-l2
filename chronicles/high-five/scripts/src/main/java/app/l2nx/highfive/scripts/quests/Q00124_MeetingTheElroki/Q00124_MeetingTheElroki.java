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
package app.l2nx.highfive.scripts.quests.Q00124_MeetingTheElroki;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Meeting the Elroki (124)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00124_MeetingTheElroki implements Script {
    // NPCs
    private static final int MARQUEZ = 32113;
    private static final int MUSHIKA = 32114;
    private static final int ASAMAH = 32115;
    private static final int KARAKAWEI = 32117;
    private static final int MANTARASA = 32118;

    // Item
    private static final int MANTARASA_EGG = 8778;

    // Misc
    private static final int MIN_LEVEL = 75;

    private static final int MARQUEZS_REQUEST = 1;
    private static final int MEET_MUSHIKA = 2;
    private static final int SPEAK_WITH_ASAMAH = 3;
    private static final int ASK_KARAKAWEI = 4;
    private static final int FIND_THE_EGG = 5;
    private static final int BRING_THE_EGG = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 124).items(MANTARASA_EGG);

        quest.start(MARQUEZ)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32113-01a.htm")
                .offer("32113-01.htm")
                .pages("32113-02.htm")
                .accept("32113-03.html");
        quest.talk(MARQUEZ).atStep(MARQUEZS_REQUEST).open("32113-05.html");
        quest.talk(MARQUEZ).atStep(MEET_MUSHIKA).open("32113-06.html");
        quest.talk(MARQUEZ)
                .atStep(SPEAK_WITH_ASAMAH, ASK_KARAKAWEI, FIND_THE_EGG)
                .open("32113-07.html");
        advance(quest, MARQUEZ, "32113-04.html", MARQUEZS_REQUEST, MEET_MUSHIKA);

        quest.talk(MUSHIKA).atStep(MARQUEZS_REQUEST).open("32114-01.html");
        quest.talk(MUSHIKA).atStep(MEET_MUSHIKA).open("32114-02.html");
        quest.talk(MUSHIKA)
                .atStep(SPEAK_WITH_ASAMAH, ASK_KARAKAWEI, FIND_THE_EGG, BRING_THE_EGG)
                .open("32114-03.html");
        advance(quest, MUSHIKA, "32114-04.html", MEET_MUSHIKA, SPEAK_WITH_ASAMAH);

        quest.talk(ASAMAH).atStep(MARQUEZS_REQUEST, MEET_MUSHIKA).open("32115-01.html");
        quest.talk(ASAMAH).atStep(SPEAK_WITH_ASAMAH).open("32115-02.html");
        quest.talk(ASAMAH).atStep(ASK_KARAKAWEI).open("32115-07.html");
        quest.talk(ASAMAH).atStep(FIND_THE_EGG).open("32115-08.html");
        quest.talk(ASAMAH).atStep(BRING_THE_EGG).run(this::reward);
        quest.link(ASAMAH, "32115-03.html", "32115-04.html", "32115-05.html")
                .atStep(SPEAK_WITH_ASAMAH)
                .open();
        advance(quest, ASAMAH, "32115-06.html", SPEAK_WITH_ASAMAH, ASK_KARAKAWEI);

        quest.talk(KARAKAWEI)
                .atStep(MARQUEZS_REQUEST, MEET_MUSHIKA, SPEAK_WITH_ASAMAH)
                .open("32117-01.html");
        quest.talk(KARAKAWEI).atStep(ASK_KARAKAWEI).open("32117-02.html");
        quest.talk(KARAKAWEI).atStep(FIND_THE_EGG).open("32117-07.html");
        quest.talk(KARAKAWEI).atStep(BRING_THE_EGG).open("32117-06.html");
        quest.link(KARAKAWEI, "32117-03.html", "32117-04.html")
                .atStep(ASK_KARAKAWEI)
                .open();
        advance(quest, KARAKAWEI, "32117-05.html", ASK_KARAKAWEI, FIND_THE_EGG);

        quest.talk(MANTARASA)
                .atStep(MARQUEZS_REQUEST, MEET_MUSHIKA, SPEAK_WITH_ASAMAH, ASK_KARAKAWEI)
                .open("32118-01.html");
        quest.talk(MANTARASA).atStep(FIND_THE_EGG).open("32118-03.html");
        quest.talk(MANTARASA).atStep(BRING_THE_EGG).open("32118-02.html");
        quest.giveAgain(items, MANTARASA, MANTARASA_EGG, BRING_THE_EGG);
        quest.link(MANTARASA, "32118-04.html").atStep(FIND_THE_EGG).run(this::takeTheEgg);
    }

    private void advance(QuestRegistration quest, int npc, String page, int from, int to) {
        quest.link(npc, page).atStep(from).run(click -> {
            click.progress().advanceTo(to);
            click.open(page);
        });
    }

    private void takeTheEgg(QuestClick click) {
        items.give(click.player(), MANTARASA_EGG, 1);
        click.progress().advanceTo(BRING_THE_EGG);
        click.open("32118-04.html");
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), MANTARASA_EGG)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 100013);
        quests.rewardExperience(talk.player(), 301922, 30294);
        talk.progress().finish();
        talk.open("32115-09.html");
    }
}
