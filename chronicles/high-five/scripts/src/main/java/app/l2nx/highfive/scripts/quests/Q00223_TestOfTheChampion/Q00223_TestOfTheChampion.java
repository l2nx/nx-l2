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
package app.l2nx.highfive.scripts.quests.Q00223_TestOfTheChampion;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Set;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Champion (223)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00223_TestOfTheChampion implements Script {
    // NPCs
    private static final int TRADER_GROOT = 30093;
    private static final int CAPTAIN_MOUEN = 30196;
    private static final int VETERAN_ASCALON = 30624;
    private static final int MASON = 30625;

    // Items
    private static final int ASCALONS_1ST_LETTER = 3277;
    private static final int MASONS_LETTER = 3278;
    private static final int IRON_ROSE_RING = 3279;
    private static final int ASCALONS_2ND_LETTER = 3280;
    private static final int WHITE_ROSE_INSIGNIA = 3281;
    private static final int GROOTS_LETTER = 3282;
    private static final int ASCALONS_3RD_LETTER = 3283;
    private static final int MOUENS_1ST_ORDER = 3284;
    private static final int MOUENS_2ND_ORDER = 3285;
    private static final int MOUENS_LETTER = 3286;
    private static final int HARPYS_EGG = 3287;
    private static final int MEDUSA_VENOM = 3288;
    private static final int WINDSUS_BILE = 3289;
    private static final int BLOODY_AXE_HEAD = 3290;
    private static final int ROAD_RATMAN_HEAD = 3291;
    private static final int LETO_LIZARDMAN_FANG = 3292;

    // Reward
    private static final int MARK_OF_CHAMPION = 3276;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int HARPY = 20145;
    private static final int MEDUSA = 20158;
    private static final int ROAD_SCAVENGER = 20551;
    private static final int WINDSUS = 20553;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int LETO_LIZARDMAN_ARCHER = 20578;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int BLOODY_AXE_ELITE = 20780;

    // Quest Monster
    private static final int HARPY_MATRIARCH = 27088;
    private static final int ROAD_COLLECTOR = 27089;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES = Set.of(PlayerClass.WARRIOR, PlayerClass.ORC_RAIDER);

    private static final int MEET_MASON = 1;
    private static final int AVENGE_MASON = 2;
    private static final int RETURN_TO_MASON = 3;
    private static final int BRING_MASONS_LETTER = 4;
    private static final int MEET_GROOT = 5;
    private static final int GATHER_THE_INGREDIENTS = 6;
    private static final int RETURN_TO_GROOT = 7;
    private static final int BRING_GROOTS_LETTER = 8;
    private static final int MEET_MOUEN = 9;
    private static final int HUNT_THE_SCAVENGERS = 10;
    private static final int RETURN_TO_MOUEN = 11;
    private static final int HUNT_THE_LIZARDMEN = 12;
    private static final int RETURN_WITH_THE_FANGS = 13;
    private static final int RETURN = 14;

    private static final int HEADS = 10;
    private static final int FANGS = 10;
    private static final int INGREDIENTS = 30;
    private static final Duration STAY_OF_THE_HELP = Duration.ofMinutes(10);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;

    private final ScriptState<Prey> preys = ScriptState.of(Prey.class, Prey::new);

    private static final class Prey {
        /** By a player on the quest: a monster calls for help once or never. */
        private boolean struck;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 223)
                .items(
                        ASCALONS_1ST_LETTER,
                        MASONS_LETTER,
                        IRON_ROSE_RING,
                        ASCALONS_2ND_LETTER,
                        WHITE_ROSE_INSIGNIA,
                        GROOTS_LETTER,
                        ASCALONS_3RD_LETTER,
                        MOUENS_1ST_ORDER,
                        MOUENS_2ND_ORDER,
                        MOUENS_LETTER,
                        HARPYS_EGG,
                        MEDUSA_VENOM,
                        WINDSUS_BILE,
                        BLOODY_AXE_HEAD,
                        ROAD_RATMAN_HEAD,
                        LETO_LIZARDMAN_FANG);

        registerAscalon(quest);
        registerMason(quest);
        registerGroot(quest);
        registerMouen(quest);
        registerTheHunt(quest);
        registerTheAmbushes(on);
    }

    private void registerAscalon(QuestRegistration quest) {
        quest.start(VETERAN_ASCALON)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30624-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30624-01.html")
                .offer(player -> player.getPlayerClass() == PlayerClass.WARRIOR ? "30624-03.htm" : "30624-04.html")
                .pages("30624-05.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(VETERAN_ASCALON).atStep(MEET_MASON).open("30624-07.html");
        quest.talk(VETERAN_ASCALON).atStep(AVENGE_MASON, RETURN_TO_MASON).open("30624-08.html");
        quest.talk(VETERAN_ASCALON).atStep(BRING_MASONS_LETTER).open("30624-09.html");
        quest.link(VETERAN_ASCALON, "30624-10.html")
                .atStep(BRING_MASONS_LETTER)
                .run(click -> handOver(click, MASONS_LETTER, ASCALONS_2ND_LETTER, MEET_GROOT, "30624-10.html"));
        quest.talk(VETERAN_ASCALON).atStep(MEET_GROOT).open("30624-11.html");
        quest.talk(VETERAN_ASCALON)
                .atStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT)
                .open("30624-12.html");
        quest.talk(VETERAN_ASCALON).atStep(BRING_GROOTS_LETTER).open("30624-13.html");
        quest.link(VETERAN_ASCALON, "30624-14.html")
                .atStep(BRING_GROOTS_LETTER)
                .run(click -> handOver(click, GROOTS_LETTER, ASCALONS_3RD_LETTER, MEET_MOUEN, "30624-14.html"));
        quest.talk(VETERAN_ASCALON).atStep(MEET_MOUEN).open("30624-15.html");
        quest.talk(VETERAN_ASCALON)
                .atStep(HUNT_THE_SCAVENGERS, RETURN_TO_MOUEN, HUNT_THE_LIZARDMEN, RETURN_WITH_THE_FANGS)
                .open("30624-16.html");
        quest.talk(VETERAN_ASCALON).atStep(RETURN).run(this::reward);
        quest.giveAgain(items, VETERAN_ASCALON, ASCALONS_1ST_LETTER, MEET_MASON);
        quest.giveAgain(items, VETERAN_ASCALON, ASCALONS_2ND_LETTER, MEET_GROOT);
        quest.giveAgain(items, VETERAN_ASCALON, ASCALONS_3RD_LETTER, MEET_MOUEN);
    }

    private void registerMason(QuestRegistration quest) {
        quest.talk(MASON).atStep(MEET_MASON).open("30625-01.html");
        quest.link(MASON, "30625-02.html").atStep(MEET_MASON).open();
        quest.link(MASON, "30625-03.html")
                .atStep(MEET_MASON)
                .run(click -> handOver(click, ASCALONS_1ST_LETTER, IRON_ROSE_RING, AVENGE_MASON, "30625-03.html"));
        quest.talk(MASON).atStep(AVENGE_MASON, RETURN_TO_MASON).run(this::bringTheHeads);
        quest.talk(MASON).atStep(BRING_MASONS_LETTER).open("30625-06.html");
        quest.talk(MASON)
                .atStep(
                        MEET_GROOT,
                        GATHER_THE_INGREDIENTS,
                        RETURN_TO_GROOT,
                        BRING_GROOTS_LETTER,
                        MEET_MOUEN,
                        HUNT_THE_SCAVENGERS,
                        RETURN_TO_MOUEN,
                        HUNT_THE_LIZARDMEN,
                        RETURN_WITH_THE_FANGS,
                        RETURN)
                .open("30625-07.html");
        quest.giveAgain(items, MASON, MASONS_LETTER, BRING_MASONS_LETTER);
    }

    private void registerGroot(QuestRegistration quest) {
        quest.talk(TRADER_GROOT).atStep(MEET_GROOT).open("30093-01.html");
        quest.link(TRADER_GROOT, "30093-02.html")
                .atStep(MEET_GROOT)
                .run(click -> handOver(
                        click, ASCALONS_2ND_LETTER, WHITE_ROSE_INSIGNIA, GATHER_THE_INGREDIENTS, "30093-02.html"));
        quest.talk(TRADER_GROOT).atStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT).run(this::bringTheIngredients);
        quest.talk(TRADER_GROOT).atStep(BRING_GROOTS_LETTER).open("30093-05.html");
        quest.talk(TRADER_GROOT)
                .atStep(
                        MEET_MOUEN,
                        HUNT_THE_SCAVENGERS,
                        RETURN_TO_MOUEN,
                        HUNT_THE_LIZARDMEN,
                        RETURN_WITH_THE_FANGS,
                        RETURN)
                .open("30093-06.html");
        quest.giveAgain(items, TRADER_GROOT, GROOTS_LETTER, BRING_GROOTS_LETTER);
    }

    private void registerMouen(QuestRegistration quest) {
        quest.talk(CAPTAIN_MOUEN).atStep(MEET_MOUEN).open("30196-01.html");
        quest.link(CAPTAIN_MOUEN, "30196-02.html").atStep(MEET_MOUEN).open();
        quest.link(CAPTAIN_MOUEN, "30196-03.html")
                .atStep(MEET_MOUEN)
                .run(click ->
                        handOver(click, ASCALONS_3RD_LETTER, MOUENS_1ST_ORDER, HUNT_THE_SCAVENGERS, "30196-03.html"));
        quest.talk(CAPTAIN_MOUEN)
                .atStep(HUNT_THE_SCAVENGERS, RETURN_TO_MOUEN)
                .run(talk -> talk.open(
                        items.count(talk.player(), ROAD_RATMAN_HEAD) < HEADS ? "30196-04.html" : "30196-05.html"));
        quest.link(CAPTAIN_MOUEN, "30196-06.html")
                .atStep(HUNT_THE_SCAVENGERS, RETURN_TO_MOUEN)
                .run(this::joinTheFight);
        quest.talk(CAPTAIN_MOUEN)
                .atStep(HUNT_THE_LIZARDMEN, RETURN_WITH_THE_FANGS)
                .run(this::bringTheFangs);
        quest.talk(CAPTAIN_MOUEN).atStep(RETURN).open("30196-09.html");
        quest.giveAgain(items, CAPTAIN_MOUEN, MOUENS_LETTER, RETURN);
    }

    /** Trophies the player has destroyed can be hunted for again, so each hunt goes on until they are handed over. */
    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(BLOODY_AXE_ELITE)
                .atStep(AVENGE_MASON, RETURN_TO_MASON)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), BLOODY_AXE_HEAD, 1, HEADS)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_MASON);
                    }
                });

        quest.kill(HARPY, HARPY_MATRIARCH)
                .atStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT)
                .byKiller()
                .run(kill -> gather(kill, HARPYS_EGG, 2));
        quest.kill(MEDUSA)
                .atStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT)
                .byKiller()
                .run(kill -> gather(kill, MEDUSA_VENOM, 3));
        quest.kill(WINDSUS)
                .atStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT)
                .byKiller()
                .run(kill -> gather(kill, WINDSUS_BILE, 3));

        quest.kill(ROAD_SCAVENGER, ROAD_COLLECTOR)
                .atStep(HUNT_THE_SCAVENGERS, RETURN_TO_MOUEN)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), ROAD_RATMAN_HEAD, 1, HEADS)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_MOUEN);
                    }
                });

        quest.kill(
                        LETO_LIZARDMAN,
                        LETO_LIZARDMAN_ARCHER,
                        LETO_LIZARDMAN_SOLDIER,
                        LETO_LIZARDMAN_WARRIOR,
                        LETO_LIZARDMAN_SHAMAN,
                        LETO_LIZARDMAN_OVERLORD)
                .atStep(HUNT_THE_LIZARDMEN, RETURN_WITH_THE_FANGS)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), LETO_LIZARDMAN_FANG, 1, FANGS)) {
                        kill.progress().advanceQuietlyTo(RETURN_WITH_THE_FANGS);
                    }
                });
    }

    private void registerTheAmbushes(ScriptRegistration on) {
        on.npc(BLOODY_AXE_ELITE)
                .attack(hit -> struck(
                        hit,
                        player -> progressOf(player).isAtStep(AVENGE_MASON, RETURN_TO_MASON)
                                && (items.count(player, BLOODY_AXE_HEAD) < HEADS),
                        () -> callHelp(hit, BLOODY_AXE_ELITE)));
        on.npc(HARPY)
                .attack(hit -> struck(
                        hit,
                        player -> progressOf(player).isAtStep(GATHER_THE_INGREDIENTS, RETURN_TO_GROOT)
                                && (items.count(player, HARPYS_EGG) < INGREDIENTS),
                        () -> callOneOrTwo(hit, HARPY_MATRIARCH)));
        on.npc(ROAD_SCAVENGER)
                .attack(hit -> struck(
                        hit,
                        player -> progressOf(player).isAtStep(HUNT_THE_SCAVENGERS, RETURN_TO_MOUEN)
                                && (items.count(player, ROAD_RATMAN_HEAD) < HEADS),
                        () -> callOneOrTwo(hit, ROAD_COLLECTOR)));
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, ASCALONS_1ST_LETTER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, player.getPlayerClass() == PlayerClass.WARRIOR ? 72 : 64);
            SecondClassDiamonds.given(player);
            click.open("30624-06a.htm");
        } else {
            click.open("30624-06.htm");
        }
    }

    private void handOver(QuestClick click, int brought, int received, int nextStep, String page) {
        if (!items.take(click.player(), brought, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), received, 1);
        click.progress().advanceTo(nextStep);
        click.open(page);
    }

    private void bringTheHeads(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, BLOODY_AXE_HEAD) < HEADS) {
            talk.open("30625-04.html");
            return;
        }

        items.takeAll(player, IRON_ROSE_RING, BLOODY_AXE_HEAD);
        items.give(player, MASONS_LETTER, 1);
        talk.progress().advanceTo(BRING_MASONS_LETTER);
        talk.open("30625-05.html");
    }

    private void gather(QuestKill kill, int ingredient, int count) {
        if (items.collect(kill.player(), kill.npc(), ingredient, count, INGREDIENTS)
                && hasTheIngredients(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN_TO_GROOT);
        }
    }

    private boolean hasTheIngredients(Player player) {
        return (items.count(player, HARPYS_EGG) >= INGREDIENTS)
                && (items.count(player, MEDUSA_VENOM) >= INGREDIENTS)
                && (items.count(player, WINDSUS_BILE) >= INGREDIENTS);
    }

    private void bringTheIngredients(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheIngredients(player)) {
            talk.open("30093-03.html");
            return;
        }

        items.takeAll(player, WHITE_ROSE_INSIGNIA, HARPYS_EGG, MEDUSA_VENOM, WINDSUS_BILE);
        items.give(player, GROOTS_LETTER, 1);
        talk.progress().advanceTo(BRING_GROOTS_LETTER);
        talk.open("30093-04.html");
    }

    private void joinTheFight(QuestClick click) {
        final Player player = click.player();
        if (items.count(player, ROAD_RATMAN_HEAD) < HEADS) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, MOUENS_1ST_ORDER, ROAD_RATMAN_HEAD);
        items.give(player, MOUENS_2ND_ORDER, 1);
        click.progress().advanceTo(HUNT_THE_LIZARDMEN);
        click.open("30196-06.html");
    }

    private void bringTheFangs(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, LETO_LIZARDMAN_FANG) < FANGS) {
            talk.open("30196-07.html");
            return;
        }

        items.takeAll(player, MOUENS_2ND_ORDER, LETO_LIZARDMAN_FANG);
        items.give(player, MOUENS_LETTER, 1);
        talk.progress().advanceTo(RETURN);
        talk.open("30196-08.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, MOUENS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 229_764);
        items.give(player, MARK_OF_CHAMPION, 1);
        quests.rewardExperience(player, 1_270_742, 87_200);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30624-17.html");
    }

    /** The first hit of a player on the quest decides, whatever they hunt for. */
    private void struck(Attack hit, Predicate<Player> huntsIt, Runnable ambush) {
        final Prey prey = preys.of(hit.npc());
        if (prey.struck || !progressOf(hit.player()).isStarted()) {
            return;
        }

        prey.struck = true;
        if (huntsIt.test(hit.player()) && ClockBridge.random().nextBoolean()) {
            ambush.run();
        }
    }

    private void callOneOrTwo(Attack hit, int helper) {
        callHelp(hit, helper);
        if (ClockBridge.random().nextInt(10) >= 7) {
            callHelp(hit, helper);
        }
    }

    private void callHelp(Attack hit, int helper) {
        final Npc called = spawns.spawnNear(helper, hit.npc().getLocation());
        ai.attack(called, hit.player());
        timers.with(called).after(STAY_OF_THE_HELP, () -> {
            // The kill is told a while after the death.
            if (!called.isDead()) {
                spawns.despawn(called);
            }
        });
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, getClass());
    }
}
