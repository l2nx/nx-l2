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
package app.l2nx.highfive.scripts.quests.Q00222_TestOfTheDuelist;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Duelist (222)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00222_TestOfTheDuelist implements Script {
    // NPC
    private static final int DUELIST_KAIEN = 30623;

    // Items
    private static final int ORDER_GLUDIO = 2763;
    private static final int ORDER_DION = 2764;
    private static final int ORDER_GIRAN = 2765;
    private static final int ORDER_OREN = 2766;
    private static final int ORDER_ADEN = 2767;
    private static final int PUNCHERS_SHARD = 2768;
    private static final int NOBLE_ANTS_FEELER = 2769;
    private static final int DRONES_CHITIN = 2770;
    private static final int DEAD_SEEKER_FANG = 2771;
    private static final int OVERLORD_NECKLACE = 2772;
    private static final int FETTERED_SOULS_CHAIN = 2773;
    private static final int CHIEDS_AMULET = 2774;
    private static final int ENCHANTED_EYE_MEAT = 2775;
    private static final int TAMRIN_ORCS_RING = 2776;
    private static final int TAMRIN_ORCS_ARROW = 2777;
    private static final int FINAL_ORDER = 2778;
    private static final int EXCUROS_SKIN = 2779;
    private static final int KRATORS_SHARD = 2780;
    private static final int GRANDIS_SKIN = 2781;
    private static final int TIMAK_ORCS_BELT = 2782;
    private static final int LAKINS_MACE = 2783;

    // Reward
    private static final int MARK_OF_DUELIST = 2762;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int PUNCHER = 20085;
    private static final int NOBLE_ANT_LEADER = 20090;
    private static final int DEAD_SEEKER = 20202;
    private static final int EXCURO = 20214;
    private static final int KRATOR = 20217;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int FETTERED_SOUL = 20552;
    private static final int GRANDIS = 20554;
    private static final int ENCHANTED_MONSTEREYE = 20564;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int TIMAK_ORC_OVERLORD = 20588;
    private static final int TAMLIN_ORC = 20601;
    private static final int TAMLIN_ORC_ARCHER = 20602;
    private static final int LAKIN = 20604;

    /** What each monster of the five territories leaves. */
    private static final Map<Integer, Integer> TERRITORIES = Map.of(
            PUNCHER, PUNCHERS_SHARD,
            NOBLE_ANT_LEADER, NOBLE_ANTS_FEELER,
            MARSH_STAKATO_DRONE, DRONES_CHITIN,
            DEAD_SEEKER, DEAD_SEEKER_FANG,
            BREKA_ORC_OVERLORD, OVERLORD_NECKLACE,
            FETTERED_SOUL, FETTERED_SOULS_CHAIN,
            LETO_LIZARDMAN_OVERLORD, CHIEDS_AMULET,
            ENCHANTED_MONSTEREYE, ENCHANTED_EYE_MEAT,
            TAMLIN_ORC, TAMRIN_ORCS_RING,
            TAMLIN_ORC_ARCHER, TAMRIN_ORCS_ARROW);

    private static final int VICTORIES_IN_A_TERRITORY = 10;

    /** What each monster of the final order leaves. */
    private static final Map<Integer, Integer> KINGDOM = Map.of(
            EXCURO, EXCUROS_SKIN,
            KRATOR, KRATORS_SHARD,
            GRANDIS, GRANDIS_SKIN,
            TIMAK_ORC_OVERLORD, TIMAK_ORCS_BELT,
            LAKIN, LAKINS_MACE);

    private static final int VICTORIES_IN_THE_KINGDOM = 3;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.WARRIOR, PlayerClass.ELVEN_KNIGHT, PlayerClass.PALUS_KNIGHT, PlayerClass.ORC_MONK);

    private static final int HEAR_THE_LIST = 1;
    private static final int HUNT_IN_THE_TERRITORIES = 2;
    private static final int RETURN_FROM_THE_TERRITORIES = 3;
    private static final int FINAL_TEST = 4;
    private static final int RETURN = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 222)
                .items(
                        ORDER_GLUDIO,
                        ORDER_DION,
                        ORDER_GIRAN,
                        ORDER_OREN,
                        ORDER_ADEN,
                        PUNCHERS_SHARD,
                        NOBLE_ANTS_FEELER,
                        DRONES_CHITIN,
                        DEAD_SEEKER_FANG,
                        OVERLORD_NECKLACE,
                        FETTERED_SOULS_CHAIN,
                        CHIEDS_AMULET,
                        ENCHANTED_EYE_MEAT,
                        TAMRIN_ORCS_RING,
                        TAMRIN_ORCS_ARROW,
                        FINAL_ORDER,
                        EXCUROS_SKIN,
                        KRATORS_SHARD,
                        GRANDIS_SKIN,
                        TIMAK_ORCS_BELT,
                        LAKINS_MACE);

        quest.start(DUELIST_KAIEN)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30623-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30623-01.html")
                .offer("30623-03.htm")
                .link("30623-04.htm", player -> player.getRace() == Race.ORC ? "30623-05.htm" : "30623-04.htm")
                .pages("30623-06.htm")
                .accept("ACCEPT", this::begin);

        quest.talk(DUELIST_KAIEN).atStep(HEAR_THE_LIST).open("30623-07.html");
        quest.link(DUELIST_KAIEN, "30623-08.html")
                .atStep(HEAR_THE_LIST, HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .run(this::hearTheList);
        quest.link(DUELIST_KAIEN, "30623-07.html", "30623-09.html", "30623-10.html", "30623-11.html", "30623-12.html")
                .atStep(HEAR_THE_LIST, HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .open();
        quest.talk(DUELIST_KAIEN)
                .atStep(HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .run(talk -> talk.open(
                        hasEach(talk.player(), TERRITORIES, VICTORIES_IN_A_TERRITORY)
                                ? "30623-13.html"
                                : "30623-14.html"));
        quest.link(DUELIST_KAIEN, "30623-15.html")
                .atStep(HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .open();
        quest.link(DUELIST_KAIEN, "30623-16.html")
                .atStep(HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .run(this::takeTheFinalOrder);
        quest.talk(DUELIST_KAIEN).atStep(FINAL_TEST, RETURN).run(this::reward);

        TERRITORIES.forEach((monster, trophy) -> quest.kill(monster)
                .atStep(HEAR_THE_LIST, HUNT_IN_THE_TERRITORIES, RETURN_FROM_THE_TERRITORIES)
                .byKiller()
                .run(kill -> winInATerritory(kill, trophy)));
        // Kaien allows friends to help with the final test, so theirs may be the last blow.
        KINGDOM.forEach((monster, trophy) -> quest.kill(monster)
                .atStep(FINAL_TEST, RETURN)
                .byRandomMember(player -> items.count(player, trophy) < VICTORIES_IN_THE_KINGDOM)
                .run(kill -> winInTheKingdom(kill, trophy)));
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, ORDER_GLUDIO, 1);
        items.give(player, ORDER_DION, 1);
        items.give(player, ORDER_GIRAN, 1);
        items.give(player, ORDER_OREN, 1);
        items.give(player, ORDER_ADEN, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, player.getPlayerClass() == PlayerClass.PALUS_KNIGHT ? 104 : 72);
            SecondClassDiamonds.given(player);
            click.open("30623-07a.htm");
        } else {
            click.open("30623-07.htm");
        }
    }

    /** The last page of the list leads back to its first one. */
    private void hearTheList(QuestClick click) {
        if (click.progress().isAtStep(HEAR_THE_LIST)) {
            click.progress().advanceTo(HUNT_IN_THE_TERRITORIES);
        }
        click.open("30623-08.html");
    }

    private void winInATerritory(QuestKill kill, int trophy) {
        final Player player = kill.player();
        if (items.collect(player, kill.npc(), trophy, 1, VICTORIES_IN_A_TERRITORY)
                && hasEach(player, TERRITORIES, VICTORIES_IN_A_TERRITORY)) {
            kill.progress().advanceQuietlyTo(RETURN_FROM_THE_TERRITORIES);
        }
    }

    private void takeTheFinalOrder(QuestClick click) {
        final Player player = click.player();
        if (!hasEach(player, TERRITORIES, VICTORIES_IN_A_TERRITORY)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(
                player,
                TERRITORIES.values().stream().mapToInt(Integer::intValue).toArray());
        items.takeAll(player, ORDER_GLUDIO, ORDER_DION, ORDER_GIRAN, ORDER_OREN, ORDER_ADEN);
        items.give(player, FINAL_ORDER, 1);
        click.progress().advanceTo(FINAL_TEST);
        click.open("30623-16.html");
    }

    private void winInTheKingdom(QuestKill kill, int trophy) {
        final Player player = kill.player();
        if (items.collect(player, kill.npc(), trophy, 1, VICTORIES_IN_THE_KINGDOM)
                && hasEach(player, KINGDOM, VICTORIES_IN_THE_KINGDOM)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasEach(player, KINGDOM, VICTORIES_IN_THE_KINGDOM)) {
            talk.open("30623-17.html");
            return;
        }

        items.rewardAdena(player, 161_806);
        items.give(player, MARK_OF_DUELIST, 1);
        quests.rewardExperience(player, 894_888, 61_408);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30623-18.html");
    }

    private boolean hasEach(Player player, Map<Integer, Integer> trophies, int victories) {
        return trophies.values().stream().allMatch(trophy -> items.count(player, trophy) >= victories);
    }
}
