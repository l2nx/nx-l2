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
package app.l2nx.highfive.scripts.quests.Q00708_PathToBecomingALordGludio;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.Appointment;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.scripts.quests.lordship.Confidants;
import app.l2nx.highfive.scripts.quests.lordship.Ringleader;
import app.l2nx.highfive.scripts.quests.lordship.Ringleaders;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Gludio (708)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00708_PathToBecomingALordGludio implements Script {
    private static final int GLUDIO_CASTLE = 1;

    // NPCs
    private static final int SAYRES = 35100;
    private static final int PINTER = 30298;
    private static final int BATHIS = 30332;

    // Monsters
    private static final int HEADLESS_KNIGHT = 20280;
    private static final List<Integer> SKELETONS = List.of(
            20045, // Skeleton Scout
            20051, // Skeleton Bowman
            20099); // Skeleton

    // Items
    private static final int HEADLESS_KNIGHT_ARMOR = 13848;
    private static final List<ItemHolder> SUPPLIES = List.of(
            Items.item(1867, 100), // Animal Skin
            Items.item(1865, 100), // Varnish
            Items.item(1869, 100), // Iron Ore
            Items.item(1879, 49)); // Cokes

    // Steps
    private static final int WAIT_FOR_SAYRES = 1;
    private static final int FIND_A_CONFIDANT = 2;
    private static final int WAIT_FOR_THE_CONFIDANT = 3;
    private static final int HEAR_ABOUT_THE_SUPPLIES = 4;
    private static final int LOOK_FOR_THE_GOODS = 5;
    private static final int HUNT_THE_KNIGHT = 6;
    private static final int REPORT_TO_BATHIS = 7;
    private static final int DELIVER_THE_SUPPLIES = 8;
    private static final int RETURN_TO_THE_CASTLE = 9;

    private final Quests quests;
    private final Items items;
    private final Speech speech;
    private final CastleLords lords;
    private final Confidants confidants;
    private final Ringleaders ringleaders;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 708).items(HEADLESS_KNIGHT_ARMOR);

        registerSayres(on, quest);
        registerBathis(quest);
        registerPinter(on, quest);
        ringleaders.hunt(
                on,
                quest,
                Ringleader.builder()
                        .quest(getClass())
                        .npcId(HEADLESS_KNIGHT)
                        .followers(SKELETONS)
                        .trophy(HEADLESS_KNIGHT_ARMOR)
                        .huntStep(HUNT_THE_KNIGHT)
                        .reportStep(REPORT_TO_BATHIS)
                        .build());
    }

    private void registerSayres(ScriptRegistration on, QuestRegistration quest) {
        lords.offer(quest, GLUDIO_CASTLE, SAYRES).pages("35100-02.html").accept("35100-03.html");
        quest.talk(SAYRES).atStep(WAIT_FOR_SAYRES).run(lords.atCourt(GLUDIO_CASTLE, "35100-04.html"));
        quest.link(SAYRES, "35100-05.html").atStep(WAIT_FOR_SAYRES).run(lords.byLord(GLUDIO_CASTLE, click -> {
            click.progress().advanceTo(FIND_A_CONFIDANT);
            click.open("35100-05.html");
        }));
        quest.talk(SAYRES).atStep(FIND_A_CONFIDANT).run(lords.atCourt(GLUDIO_CASTLE, "35100-06.html"));
        quest.talk(SAYRES).atStep(HEAR_ABOUT_THE_SUPPLIES).run(lords.atCourt(GLUDIO_CASTLE, talk -> {
            talk.progress().advanceTo(LOOK_FOR_THE_GOODS);
            talk.open("35100-09.html");
        }));
        quest.talk(SAYRES)
                .atStep(LOOK_FOR_THE_GOODS, HUNT_THE_KNIGHT, REPORT_TO_BATHIS)
                .run(lords.atCourt(GLUDIO_CASTLE, "35100-10.html"));
        quest.talk(SAYRES).atStep(DELIVER_THE_SUPPLIES).run(lords.atCourt(GLUDIO_CASTLE, "35100-09.html"));
        quest.talk(SAYRES).atStep(RETURN_TO_THE_CASTLE).run(lords.atCourt(GLUDIO_CASTLE, "35100-11.html"));
        quest.link(SAYRES, "35100-12.html")
                .atStep(RETURN_TO_THE_CASTLE)
                .run(lords.crowning(
                        GLUDIO_CASTLE,
                        NpcStringId.S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_GLUDIO_LONG_MAY_HE_REIGN,
                        "35100-12.html"));

        confidants.appoint(
                on,
                quest,
                Appointment.builder()
                        .quest(getClass())
                        .castleId(GLUDIO_CASTLE)
                        .chamberlain(SAYRES)
                        .chooseStep(FIND_A_CONFIDANT)
                        .waitStep(WAIT_FOR_THE_CONFIDANT)
                        .question("35100-07.html")
                        .lordAbsent("35100-05a.html")
                        .accepted("35100-08.html")
                        .underway("35100-08a.html")
                        .build());
    }

    private void registerBathis(QuestRegistration quest) {
        quest.talk(BATHIS).atStep(LOOK_FOR_THE_GOODS).run(lords.toLord(GLUDIO_CASTLE, "30332-01.html"));
        quest.link(BATHIS, "30332-02.html").atStep(LOOK_FOR_THE_GOODS).run(lords.byLord(GLUDIO_CASTLE, click -> {
            click.progress().advanceTo(HUNT_THE_KNIGHT);
            click.open("30332-02.html");
        }));
        quest.talk(BATHIS).atStep(HUNT_THE_KNIGHT).run(lords.toLord(GLUDIO_CASTLE, "30332-03.html"));
        quest.talk(BATHIS)
                .atStep(REPORT_TO_BATHIS)
                .run(lords.toLord(
                        GLUDIO_CASTLE,
                        talk -> talk.open(
                                items.has(talk.player(), HEADLESS_KNIGHT_ARMOR) ? "30332-04.html" : "30332-03.html")));
        quest.link(BATHIS, "30332-05.html")
                .atStep(REPORT_TO_BATHIS)
                .run(lords.byLord(GLUDIO_CASTLE, this::showTheArmor));
    }

    private void showTheArmor(QuestClick click) {
        if (!items.take(click.player(), HEADLESS_KNIGHT_ARMOR, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(DELIVER_THE_SUPPLIES);
        speech.shout(
                click.npc(),
                NpcStringId
                        .LISTEN_YOU_VILLAGERS_OUR_LIEGE_WHO_WILL_SOON_BECOME_A_LORD_HAS_DEFEATED_THE_HEADLESS_KNIGHT_YOU_CAN_NOW_REST_EASY);
        click.open("30332-05.html");
    }

    /** The confidant alone speaks with him. */
    private void registerPinter(ScriptRegistration on, QuestRegistration quest) {
        lords.toMember(quest, PINTER, this::pageOfPinter);
        on.npc(PINTER).pages("30298-02.html");
        on.npc(PINTER).link("30298-03.html", this::offerHelp);
        on.npc(PINTER).link("30298-05.html", this::deliverTheSupplies);
    }

    /** @return {@code null} when he has nothing for this player */
    private String pageOfPinter(Player player) {
        final QuestProgress progress = confidants.questOfLord(player, GLUDIO_CASTLE, getClass());
        if (progress == null) {
            return null;
        }
        if (progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            return "30298-01.html";
        }
        if (progress.isAtStep(DELIVER_THE_SUPPLIES)) {
            return hasTheSupplies(player) ? "30298-04.html" : "30298-04a.html";
        }
        return progress.isAtStep(RETURN_TO_THE_CASTLE) ? "30298-06.html" : null;
    }

    private boolean hasTheSupplies(Player player) {
        return SUPPLIES.stream().allMatch(supply -> items.count(player, supply.getId()) >= supply.getCount());
    }

    private void offerHelp(Click click) {
        final QuestProgress progress = confidants.questOfLord(click.player(), GLUDIO_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            click.open("30298-03a.html");
            return;
        }

        progress.advanceTo(HEAR_ABOUT_THE_SUPPLIES);
        click.open("30298-03.html");
    }

    private void deliverTheSupplies(Click click) {
        final QuestProgress progress = confidants.questOfLord(click.player(), GLUDIO_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(DELIVER_THE_SUPPLIES)) {
            click.open("30298-03a.html");
        } else if (items.take(click.player(), SUPPLIES)) {
            progress.advanceTo(RETURN_TO_THE_CASTLE);
            click.open("30298-05.html");
        } else {
            click.open("30298-04a.html");
        }
    }
}
