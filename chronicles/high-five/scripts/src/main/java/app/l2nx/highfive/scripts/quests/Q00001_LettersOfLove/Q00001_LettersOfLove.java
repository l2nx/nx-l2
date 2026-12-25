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
package app.l2nx.highfive.scripts.quests.Q00001_LettersOfLove;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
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
 * Letters of Love (1)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00001_LettersOfLove implements Script {
    // NPCs
    private static final int DARIN = 30048;
    private static final int ROXXY = 30006;
    private static final int BAULRO = 30033;

    // Items
    private static final int DARINS_LETTER = 687;
    private static final int ROXXYS_KERCHIEF = 688;
    private static final int DARINS_RECEIPT = 1079;
    private static final int BAULROS_POTION = 1080;
    private static final int NECKLACE_OF_KNOWLEDGE = 906;

    // Misc
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;

    private static final int DELIVER_THE_LETTER = 1;
    private static final int BRING_THE_KERCHIEF = 2;
    private static final int FETCH_THE_POTION = 3;
    private static final int BRING_THE_POTION = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 1).items(DARINS_LETTER, ROXXYS_KERCHIEF, DARINS_RECEIPT, BAULROS_POTION);

        quest.start(DARIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30048-01.html")
                .offer("30048-02.html")
                .pages("30048-03.html", "30048-04.html", "30048-05.html")
                .accept("30048-06.htm", this::begin);
        quest.talk(DARIN).atStep(DELIVER_THE_LETTER).open("30048-07.html");
        quest.talk(DARIN).atStep(BRING_THE_KERCHIEF).run(this::takeTheKerchief);
        quest.talk(DARIN).atStep(FETCH_THE_POTION).open("30048-09.html");
        quest.talk(DARIN).atStep(BRING_THE_POTION).run(this::reward);

        quest.talk(ROXXY).atStep(DELIVER_THE_LETTER).run(this::takeTheLetter);
        quest.talk(ROXXY).atStep(BRING_THE_KERCHIEF).open("30006-02.html");
        quest.talk(ROXXY).atStep(FETCH_THE_POTION, BRING_THE_POTION).open("30006-03.html");

        quest.talk(BAULRO).atStep(FETCH_THE_POTION).run(this::takeTheReceipt);
        quest.talk(BAULRO).atStep(BRING_THE_POTION).open("30033-02.html");

        quest.giveAgain(items, DARIN, DARINS_LETTER, DELIVER_THE_LETTER);
        quest.giveAgain(items, ROXXY, ROXXYS_KERCHIEF, BRING_THE_KERCHIEF);
        quest.giveAgain(items, DARIN, DARINS_RECEIPT, FETCH_THE_POTION);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), DARINS_LETTER, 1);
        click.open("30048-06.htm");
    }

    private void takeTheLetter(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, DARINS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, ROXXYS_KERCHIEF, 1);
        talk.progress().advanceTo(BRING_THE_KERCHIEF);
        talk.open("30006-01.html");
    }

    private void takeTheKerchief(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ROXXYS_KERCHIEF, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, DARINS_RECEIPT, 1);
        talk.progress().advanceTo(FETCH_THE_POTION);
        talk.open("30048-08.html");
    }

    private void takeTheReceipt(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, DARINS_RECEIPT, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, BAULROS_POTION, 1);
        talk.progress().advanceTo(BRING_THE_POTION);
        talk.open("30033-01.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        items.give(player, NECKLACE_OF_KNOWLEDGE, 1);
        quests.rewardExperience(player, 5672, 446);
        // As written, without the rate of quest rewards.
        items.give(player, Inventory.ADENA_ID, 2466);
        talk.progress().finish();
        talk.open("30048-10.html");
    }
}
