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
package app.l2nx.highfive.scripts.quests.Q00101_SwordOfSolidarity;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Sword of Solidarity (101)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00101_SwordOfSolidarity implements Script {
    // NPCs
    private static final int ROIEN = 30008;
    private static final int ALTRAN = 30283;

    // Items
    private static final int SWORD_OF_SOLIDARITY = 738;
    private static final int BROKEN_SWORD_HANDLE = 739;
    private static final int BROKEN_BLADE_BOTTOM = 740;
    private static final int BROKEN_BLADE_TOP = 741;
    private static final int ALTRANS_NOTE = 742;
    private static final int ROIENS_LETTER = 796;
    private static final int DIRECTIONS_TO_RUINS = 937;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monsters
    private static final int TUNATH_ORC_MARKSMAN = 20361;
    private static final int TUNATH_ORC_WARRIOR = 20362;

    // Misc
    private static final int MIN_LEVEL = 9;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final double BLADE_CHANCE = 0.2;
    private static final int GUIDE_ERRAND = 100000;

    private static final int SHOW_THE_LETTER = 1;
    private static final int HUNT_THE_BLADE = 2;
    private static final int BRING_THE_BLADE = 3;
    private static final int FETCH_THE_HANDLE = 4;
    private static final int BRING_THE_HANDLE = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 101)
                .items(
                        BROKEN_SWORD_HANDLE,
                        BROKEN_BLADE_BOTTOM,
                        BROKEN_BLADE_TOP,
                        ALTRANS_NOTE,
                        ROIENS_LETTER,
                        DIRECTIONS_TO_RUINS);

        quest.start(ROIEN)
                .requires(player -> player.getRace() == Race.HUMAN, "30008-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30008-08.htm")
                .offer("30008-02.htm")
                .pages("30008-03.html", "30008-09.html")
                .accept("30008-04.htm", this::begin);
        quest.talk(ROIEN).atStep(SHOW_THE_LETTER).open("30008-05.html");
        quest.talk(ROIEN).atStep(HUNT_THE_BLADE, BRING_THE_BLADE).run(this::askAboutTheBlade);
        quest.talk(ROIEN).atStep(FETCH_THE_HANDLE).run(this::takeTheNote);
        quest.talk(ROIEN).atStep(BRING_THE_HANDLE).open("30008-07.html");

        quest.talk(ALTRAN).atStep(SHOW_THE_LETTER).run(talk -> openFor(talk, ROIENS_LETTER, "30283-01.html"));
        quest.talk(ALTRAN).atStep(HUNT_THE_BLADE, BRING_THE_BLADE).run(this::takeTheBlade);
        quest.talk(ALTRAN).atStep(FETCH_THE_HANDLE).open("30283-05.html");
        quest.talk(ALTRAN).atStep(BRING_THE_HANDLE).run(talk -> openFor(talk, BROKEN_SWORD_HANDLE, "30283-06.html"));
        quest.link(ALTRAN, "30283-02.html").atStep(SHOW_THE_LETTER).run(this::takeTheLetter);
        quest.link(ALTRAN, "30283-07.html").atStep(BRING_THE_HANDLE).run(this::reward);

        quest.giveAgain(items, ROIEN, ROIENS_LETTER, SHOW_THE_LETTER);
        quest.giveAgain(items, ALTRAN, ALTRANS_NOTE, FETCH_THE_HANDLE);
        quest.giveAgain(items, ROIEN, BROKEN_SWORD_HANDLE, BRING_THE_HANDLE);

        // Also at the next step: who has lost a piece since then finds it again.
        quest.kill(TUNATH_ORC_MARKSMAN, TUNATH_ORC_WARRIOR)
                .atStep(HUNT_THE_BLADE, BRING_THE_BLADE)
                .byKiller()
                .run(this::findAPiece);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), ROIENS_LETTER, 1);
        click.open("30008-04.htm");
    }

    private void openFor(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheLetter(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, ROIENS_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, DIRECTIONS_TO_RUINS, 1);
        click.progress().advanceTo(HUNT_THE_BLADE);
        click.open("30283-02.html");
    }

    private void findAPiece(QuestKill kill) {
        final Player player = kill.player();
        final int piece = items.has(player, BROKEN_BLADE_TOP) ? BROKEN_BLADE_BOTTOM : BROKEN_BLADE_TOP;
        if (items.has(player, piece) || !items.collect(player, kill.npc(), piece, 1, 1, 1, BLADE_CHANCE, false)) {
            return;
        }

        if (items.hasAll(player, BROKEN_BLADE_TOP, BROKEN_BLADE_BOTTOM)) {
            kill.progress().advanceTo(BRING_THE_BLADE);
        } else {
            quests.playFound(player);
        }
    }

    private void askAboutTheBlade(QuestTalk talk) {
        final Player player = talk.player();
        if (items.hasAll(player, BROKEN_BLADE_TOP, BROKEN_BLADE_BOTTOM)) {
            talk.open("30008-12.html");
        } else if (items.has(player, BROKEN_BLADE_TOP) || items.has(player, BROKEN_BLADE_BOTTOM)) {
            talk.open("30008-11.html");
        } else {
            talk.open("30008-10.html");
        }
    }

    private void takeTheBlade(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(BRING_THE_BLADE) && items.hasAll(player, BROKEN_BLADE_TOP, BROKEN_BLADE_BOTTOM)) {
            items.takeAll(player, DIRECTIONS_TO_RUINS, BROKEN_BLADE_TOP, BROKEN_BLADE_BOTTOM);
            items.give(player, ALTRANS_NOTE, 1);
            talk.progress().advanceTo(FETCH_THE_HANDLE);
            talk.open("30283-04.html");
        } else if (items.has(player, BROKEN_BLADE_TOP) || items.has(player, BROKEN_BLADE_BOTTOM)) {
            talk.open("30283-08.html");
        } else {
            talk.open("30283-03.html");
        }
    }

    private void takeTheNote(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ALTRANS_NOTE, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, BROKEN_SWORD_HANDLE, 1);
        talk.progress().advanceTo(BRING_THE_HANDLE);
        talk.open("30008-06.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, BROKEN_SWORD_HANDLE)) {
            click.openNothingHere();
            return;
        }

        if ((player.getLevel() < ROOKIE_UNDER_LEVEL) && !player.isMageClass()) {
            items.give(player, SOULSHOTS_FOR_BEGINNERS, 7000);
            player.tell(new SoundPlayed("tutorial_voice_026"));
        }
        items.give(player, SWORD_OF_SOLIDARITY, 1);
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        quests.rewardExperience(player, 25747, 2171);
        items.rewardAdena(player, 10981);
        click.progress().finish();
        quests.celebrate(player);
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        click.open("30283-07.html");
    }
}
