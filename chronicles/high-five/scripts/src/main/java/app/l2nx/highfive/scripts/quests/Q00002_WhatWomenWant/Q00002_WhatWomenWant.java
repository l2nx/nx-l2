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
package app.l2nx.highfive.scripts.quests.Q00002_WhatWomenWant;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * What Women Want (2)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00002_WhatWomenWant implements Script {
    // NPCs
    private static final int ARUJIEN = 30223;
    private static final int MIRABEL = 30146;
    private static final int HERBIEL = 30150;
    private static final int GREENIS = 30157;

    // Items
    private static final int ARUJIENS_LETTER1 = 1092;
    private static final int ARUJIENS_LETTER2 = 1093;
    private static final int ARUJIENS_LETTER3 = 1094;
    private static final int POETRY_BOOK = 689;
    private static final int GREENIS_LETTER = 693;
    private static final int EARRING = 113;

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;

    private static final int SHOW_THE_LETTER = 1;
    private static final int ASK_HERBIEL = 2;
    private static final int TELL_ARUJIEN = 3;
    private static final int DELIVER_THE_BOOK = 4;
    private static final int BRING_THE_REFUSAL = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 2)
                .items(ARUJIENS_LETTER1, ARUJIENS_LETTER2, ARUJIENS_LETTER3, POETRY_BOOK, GREENIS_LETTER);

        quest.start(ARUJIEN)
                .requires(player -> (player.getRace() == Race.ELF) || (player.getRace() == Race.HUMAN), "30223-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30223-01.html")
                .offer("30223-02.htm")
                .pages("30223-03.html")
                .accept("30223-04.htm", this::begin);
        quest.talk(ARUJIEN).atStep(SHOW_THE_LETTER).open("30223-05.html");
        quest.talk(ARUJIEN).atStep(ASK_HERBIEL).open("30223-06.html");
        quest.talk(ARUJIEN).atStep(TELL_ARUJIEN).open("30223-07.html");
        quest.talk(ARUJIEN).atStep(DELIVER_THE_BOOK).open("30223-10.html");
        quest.talk(ARUJIEN).atStep(BRING_THE_REFUSAL).run(this::reward);
        quest.link(ARUJIEN, "30223-08.html").atStep(TELL_ARUJIEN).run(this::takeTheBook);
        quest.link(ARUJIEN, "30223-09.html").atStep(TELL_ARUJIEN).run(this::giveUp);

        quest.talk(MIRABEL).atStep(SHOW_THE_LETTER).run(this::showTheLetter);
        quest.talk(MIRABEL)
                .atStep(ASK_HERBIEL, TELL_ARUJIEN, DELIVER_THE_BOOK, BRING_THE_REFUSAL)
                .open("30146-02.html");

        quest.talk(HERBIEL).atStep(ASK_HERBIEL).run(this::askHerbiel);
        quest.talk(HERBIEL)
                .atStep(TELL_ARUJIEN, DELIVER_THE_BOOK, BRING_THE_REFUSAL)
                .open("30150-02.html");

        quest.talk(GREENIS).atStep(SHOW_THE_LETTER, ASK_HERBIEL, TELL_ARUJIEN).open("30157-01.html");
        quest.talk(GREENIS).atStep(DELIVER_THE_BOOK).run(this::deliverTheBook);
        quest.talk(GREENIS).atStep(BRING_THE_REFUSAL).open("30157-03.html");
    }

    private void begin(QuestClick click) {
        items.give(click.player(), ARUJIENS_LETTER1, 1);
        click.open("30223-04.htm");
    }

    private void showTheLetter(QuestTalk talk) {
        final Player player = talk.player();
        talk.progress().advanceTo(ASK_HERBIEL);
        items.takeAll(player, ARUJIENS_LETTER1);
        items.give(player, ARUJIENS_LETTER2, 1);
        talk.open("30146-01.html");
    }

    private void askHerbiel(QuestTalk talk) {
        final Player player = talk.player();
        talk.progress().advanceTo(TELL_ARUJIEN);
        items.takeAll(player, ARUJIENS_LETTER2);
        items.give(player, ARUJIENS_LETTER3, 1);
        talk.open("30150-01.html");
    }

    private void takeTheBook(QuestClick click) {
        final Player player = click.player();
        items.takeAll(player, ARUJIENS_LETTER3);
        items.give(player, POETRY_BOOK, 1);
        click.progress().advanceTo(DELIVER_THE_BOOK);
        click.open("30223-08.html");
    }

    private void giveUp(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 450);
        quests.rewardExperience(player, 4254, 335);
        items.rewardAdena(player, 1850);
        click.progress().finish();
        click.open("30223-09.html");
    }

    private void deliverTheBook(QuestTalk talk) {
        final Player player = talk.player();
        talk.progress().advanceTo(BRING_THE_REFUSAL);
        items.takeAll(player, POETRY_BOOK);
        items.give(player, GREENIS_LETTER, 1);
        talk.open("30157-02.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        items.give(player, EARRING, 1);
        quests.rewardExperience(player, 4254, 335);
        items.rewardAdena(player, 1850);
        talk.progress().finish();
        talk.open("30223-11.html");
    }
}
