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
package app.l2nx.highfive.scripts.quests.Q00175_TheWayOfTheWarrior;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * The Way of the Warrior (175)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00175_TheWayOfTheWarrior implements Script {
    // NPCs
    private static final int PERWAN = 32133;
    private static final int KEKROPUS = 32138;

    // Items
    private static final int WOLF_TAIL = 9807;
    private static final int TAILS = 5;
    private static final int MUERTOS_CLAW = 9808;
    private static final int CLAWS = 10;

    // Buff
    private static final SkillHolder UNSEALED_ALTAR = new SkillHolder(4549, 1);

    // Rewards
    private static final int WARRIORS_SWORD = 9720;
    private static final int SOULSHOTS_NO_GRADE_FOR_ROOKIES = 5789;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monsters
    private static final int MOUNTAIN_WEREWOLF = 22235;
    private static final int[] MUERTOS = {
        22236, // Muertos Archer
        22239, // Muertos Guard
        22240, // Muertos Scout
        22242, // Muertos Warrior
        22243, // Muertos Captain
        22245, // Muertos Lieutenant
        22246 // Muertos Commander
    };

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final double TAIL_CHANCE = 0.5;
    private static final int GUIDE_ERRAND = 100000;

    private static final int VISIT_PERWAN = 1;
    private static final int HUNT_WEREWOLVES = 2;
    private static final int BRING_THE_TAILS = 3;
    private static final int LISTEN_TO_KEKROPUS = 4;
    private static final int RETURN_TO_PERWAN = 5;
    private static final int RETURN_TO_KEKROPUS = 6;
    private static final int HUNT_THE_MUERTOS = 7;
    private static final int BRING_THE_CLAWS = 8;

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 175).items(WOLF_TAIL, MUERTOS_CLAW);

        quest.start(KEKROPUS)
                .requires(player -> player.getRace() == Race.KAMAEL, "32138-04.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32138-03.htm")
                .offer("32138-01.htm")
                .pages("32138-02.htm")
                .accept("32138-05.htm");
        quest.talk(KEKROPUS)
                .atStep(VISIT_PERWAN, HUNT_WEREWOLVES, BRING_THE_TAILS)
                .open("32138-06.html");
        quest.talk(KEKROPUS).atStep(LISTEN_TO_KEKROPUS).run(talk -> advance(talk, RETURN_TO_PERWAN, "32138-07.html"));
        quest.talk(KEKROPUS).atStep(RETURN_TO_PERWAN).open("32138-08.html");
        quest.talk(KEKROPUS).atStep(RETURN_TO_KEKROPUS).open("32138-09.html");
        quest.link(KEKROPUS, "32138-10.html").atStep(RETURN_TO_KEKROPUS).run(this::takeTheTest);
        quest.talk(KEKROPUS).atStep(HUNT_THE_MUERTOS).open("32138-11.html");
        quest.talk(KEKROPUS)
                .atStep(BRING_THE_CLAWS)
                .run(talk -> talk.open(
                        items.count(talk.player(), MUERTOS_CLAW) >= CLAWS ? "32138-12.html" : "32138-11.html"));
        quest.link(KEKROPUS, "32138-13.html").atStep(BRING_THE_CLAWS).run(this::reward);

        quest.talk(PERWAN).atStep(VISIT_PERWAN).run(talk -> advance(talk, HUNT_WEREWOLVES, "32133-01.html"));
        quest.talk(PERWAN).atStep(HUNT_WEREWOLVES).open("32133-02.html");
        quest.talk(PERWAN).atStep(BRING_THE_TAILS).run(this::handOverTheTails);
        quest.talk(PERWAN).atStep(LISTEN_TO_KEKROPUS).open("32133-04.html");
        quest.talk(PERWAN).atStep(RETURN_TO_PERWAN).open("32133-05.html");
        quest.link(PERWAN, "32133-06.html").atStep(RETURN_TO_PERWAN).run(this::undergoTheRitual);
        quest.talk(PERWAN).atStep(RETURN_TO_KEKROPUS).open("32133-07.html");

        // Both hunts go on at the next step: who has lost a trophy since then finds it again.
        quest.kill(MOUNTAIN_WEREWOLF)
                .atStep(HUNT_WEREWOLVES, BRING_THE_TAILS)
                .byRandomMember(player -> items.count(player, WOLF_TAIL) < TAILS)
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), WOLF_TAIL, 1, TAILS, TAIL_CHANCE)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_TAILS);
                    }
                });
        quest.kill(MUERTOS)
                .atStep(HUNT_THE_MUERTOS, BRING_THE_CLAWS)
                .byRandomMember(player -> items.count(player, MUERTOS_CLAW) < CLAWS)
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), MUERTOS_CLAW, 1, CLAWS)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_CLAWS);
                    }
                });
    }

    private static void advance(QuestTalk talk, int step, String page) {
        talk.progress().advanceTo(step);
        talk.open(page);
    }

    private void handOverTheTails(QuestTalk talk) {
        if (items.take(talk.player(), WOLF_TAIL, TAILS)) {
            advance(talk, LISTEN_TO_KEKROPUS, "32133-03.html");
        } else {
            talk.open("32133-02.html");
        }
    }

    private void undergoTheRitual(QuestClick click) {
        click.progress().advanceTo(RETURN_TO_KEKROPUS);
        casting.cast(click.npc(), click.player(), UNSEALED_ALTAR);
        click.open("32133-06.html");
    }

    private void takeTheTest(QuestClick click) {
        click.progress().advanceTo(HUNT_THE_MUERTOS);
        click.open("32138-10.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, MUERTOS_CLAW, CLAWS)) {
            click.openNothingHere();
            return;
        }

        items.give(player, WARRIORS_SWORD, 1);
        if (player.getLevel() < ROOKIE_UNDER_LEVEL) {
            player.tell(new SoundPlayed("tutorial_voice_026"));
            items.give(player, SOULSHOTS_NO_GRADE_FOR_ROOKIES, 7000);
        }
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        quests.rewardExperience(player, 20739, 1777);
        items.rewardAdena(player, 8799);
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        click.progress().finish();
        quests.celebrate(player);
        click.open("32138-13.html");
    }
}
