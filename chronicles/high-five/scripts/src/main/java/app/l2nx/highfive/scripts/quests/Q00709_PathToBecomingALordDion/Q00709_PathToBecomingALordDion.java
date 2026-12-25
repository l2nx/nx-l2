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
package app.l2nx.highfive.scripts.quests.Q00709_PathToBecomingALordDion;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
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
 * Path to Becoming a Lord - Dion (709)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00709_PathToBecomingALordDion implements Script {
    private static final int DION_CASTLE = 2;

    // NPCs
    private static final int CROSBY = 35142;
    private static final int ROUKE = 31418;
    private static final int SOPHYA = 30735;

    // Monsters
    private static final int BLOODY_AXE_AIDE = 27392;
    private static final List<Integer> OL_MAHUMS = List.of(
            20208, // Ol Mahum Raider
            20209, // Ol Mahum Marksman
            20210, // Ol Mahum Sergeant
            20211); // Ol Mahum Captain
    private static final int[] MANDRAGORAS = {
        20154, // Mandragora Sprout
        20155, // Mandragora Sapling
        20156 // Mandragora Blossom
    };

    // Items
    private static final int MANDRAGORA_ROOT = 13849;
    private static final int BLOODY_AXE_BLACK_EPAULETTE = 13850;
    private static final int ROOTS_NEEDED = 101;

    // Steps
    private static final int WAIT_FOR_CROSBY = 1;
    private static final int FIND_A_CONFIDANT = 2;
    private static final int WAIT_FOR_THE_CONFIDANT = 3;
    private static final int HEAR_ABOUT_THE_PROBLEM = 4;
    private static final int ASK_ABOUT_THE_RESISTANCE = 5;
    private static final int HUNT_THE_AIDE = 6;
    private static final int REPORT_TO_SOPHYA = 7;
    private static final int DELIVER_THE_ROOTS = 8;
    private static final int RETURN_TO_THE_CASTLE = 9;

    private final Quests quests;
    private final Items items;
    private final CastleLords lords;
    private final Confidants confidants;
    private final Ringleaders ringleaders;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 709).items(BLOODY_AXE_BLACK_EPAULETTE, MANDRAGORA_ROOT);

        registerCrosby(on, quest);
        registerSophya(quest);
        registerRouke(on, quest);
        ringleaders.hunt(
                on,
                quest,
                Ringleader.builder()
                        .quest(getClass())
                        .npcId(BLOODY_AXE_AIDE)
                        .followers(OL_MAHUMS)
                        .trophy(BLOODY_AXE_BLACK_EPAULETTE)
                        .huntStep(HUNT_THE_AIDE)
                        .reportStep(REPORT_TO_SOPHYA)
                        .build());
        on.npc(MANDRAGORAS).kill(this::pullARoot);
    }

    private void registerCrosby(ScriptRegistration on, QuestRegistration quest) {
        lords.offer(quest, DION_CASTLE, CROSBY).pages("35142-02.html").accept("35142-03.html");
        quest.talk(CROSBY).atStep(WAIT_FOR_CROSBY).run(lords.atCourt(DION_CASTLE, talk -> {
            talk.progress().advanceTo(FIND_A_CONFIDANT);
            talk.open("35142-04.html");
        }));
        quest.talk(CROSBY).atStep(FIND_A_CONFIDANT).run(lords.atCourt(DION_CASTLE, "35142-04a.html"));
        quest.talk(CROSBY)
                .atStep(WAIT_FOR_THE_CONFIDANT, HUNT_THE_AIDE, REPORT_TO_SOPHYA, DELIVER_THE_ROOTS)
                .run(lords.atCourt(DION_CASTLE, "35142-08.html"));
        quest.talk(CROSBY).atStep(HEAR_ABOUT_THE_PROBLEM).run(lords.atCourt(DION_CASTLE, talk -> {
            talk.progress().advanceTo(ASK_ABOUT_THE_RESISTANCE);
            talk.open("35142-07.html");
        }));
        quest.talk(CROSBY).atStep(ASK_ABOUT_THE_RESISTANCE).run(lords.atCourt(DION_CASTLE, "35142-07.html"));
        quest.talk(CROSBY).atStep(RETURN_TO_THE_CASTLE).run(lords.atCourt(DION_CASTLE, "35142-09.html"));
        quest.link(CROSBY, "35142-10.html")
                .atStep(RETURN_TO_THE_CASTLE)
                .run(lords.crowning(
                        DION_CASTLE,
                        NpcStringId.S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_DION_LONG_MAY_HE_REIGN,
                        "35142-10.html"));

        confidants.appoint(
                on,
                quest,
                Appointment.builder()
                        .quest(getClass())
                        .castleId(DION_CASTLE)
                        .chamberlain(CROSBY)
                        .chooseStep(FIND_A_CONFIDANT)
                        .waitStep(WAIT_FOR_THE_CONFIDANT)
                        .question("35142-05.html")
                        .lordAbsent("35142-05a.html")
                        .accepted("35142-06.html")
                        .build());
    }

    private void registerSophya(QuestRegistration quest) {
        quest.talk(SOPHYA).atStep(ASK_ABOUT_THE_RESISTANCE).run(lords.toLord(DION_CASTLE, "30735-01.html"));
        quest.link(SOPHYA, "30735-02.html").atStep(ASK_ABOUT_THE_RESISTANCE).run(lords.byLord(DION_CASTLE, click -> {
            click.progress().advanceTo(HUNT_THE_AIDE);
            click.open("30735-02.html");
        }));
        quest.talk(SOPHYA).atStep(HUNT_THE_AIDE).run(lords.toLord(DION_CASTLE, "30735-03.html"));
        quest.talk(SOPHYA)
                .atStep(REPORT_TO_SOPHYA)
                .run(lords.toLord(
                        DION_CASTLE,
                        talk -> talk.open(
                                items.has(talk.player(), BLOODY_AXE_BLACK_EPAULETTE)
                                        ? "30735-04.html"
                                        : "30735-03.html")));
        quest.link(SOPHYA, "30735-05.html")
                .atStep(REPORT_TO_SOPHYA)
                .run(lords.byLord(DION_CASTLE, this::handOverTheEpaulette));
        quest.talk(SOPHYA).atStep(DELIVER_THE_ROOTS).run(lords.toLord(DION_CASTLE, "30735-06.html"));
    }

    private void handOverTheEpaulette(QuestClick click) {
        if (!items.take(click.player(), BLOODY_AXE_BLACK_EPAULETTE, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(DELIVER_THE_ROOTS);
        click.open("30735-05.html");
    }

    /** The confidant alone speaks with him. */
    private void registerRouke(ScriptRegistration on, QuestRegistration quest) {
        lords.toMember(quest, ROUKE, this::pageOfRouke);
        on.npc(ROUKE).pages("31418-02.html");
        on.npc(ROUKE).link("31418-03.html", this::offerHelp);
        on.npc(ROUKE).link("31418-05.html", this::deliverTheRoots);
    }

    /** @return {@code null} when he has nothing for this player */
    private String pageOfRouke(Player player) {
        final QuestProgress progress = confidants.questOfLord(player, DION_CASTLE, getClass());
        if (progress == null) {
            return null;
        }
        if (progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            return "31418-01.html";
        }
        if (progress.isAtStep(DELIVER_THE_ROOTS)) {
            return items.count(player, MANDRAGORA_ROOT) < ROOTS_NEEDED ? "31418-04a.html" : "31418-04.html";
        }
        return progress.isAtStep(RETURN_TO_THE_CASTLE) ? "31418-06.html" : null;
    }

    private void offerHelp(Click click) {
        final QuestProgress progress = confidants.questOfLord(click.player(), DION_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            click.open("35142-05a.html");
            return;
        }

        progress.advanceTo(HEAR_ABOUT_THE_PROBLEM);
        click.open("31418-03.html");
    }

    private void deliverTheRoots(Click click) {
        final Player confidant = click.player();
        final QuestProgress progress = confidants.questOfLord(confidant, DION_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(DELIVER_THE_ROOTS)) {
            click.open("35142-05a.html");
        } else if (items.count(confidant, MANDRAGORA_ROOT) < ROOTS_NEEDED) {
            click.open("31418-04a.html");
        } else {
            items.takeAll(confidant, MANDRAGORA_ROOT);
            progress.advanceTo(RETURN_TO_THE_CASTLE);
            click.open("31418-05.html");
        }
    }

    /** The confidant looks for the roots from the moment Rouke has asked for them, while the lord hunts the aide. */
    private void pullARoot(Kill kill) {
        final Player player = kill.player();
        final QuestProgress progress = confidants.questOfLord(player, DION_CASTLE, getClass());
        if (player.isOnline()
                && (progress != null)
                && progress.isAtStep(
                        HEAR_ABOUT_THE_PROBLEM,
                        ASK_ABOUT_THE_RESISTANCE,
                        HUNT_THE_AIDE,
                        REPORT_TO_SOPHYA,
                        DELIVER_THE_ROOTS)) {
            items.collect(player, kill.npc(), MANDRAGORA_ROOT, 1, ROOTS_NEEDED);
        }
    }
}
