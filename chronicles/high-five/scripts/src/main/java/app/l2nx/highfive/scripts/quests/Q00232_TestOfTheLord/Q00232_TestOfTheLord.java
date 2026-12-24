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
package app.l2nx.highfive.scripts.quests.Q00232_TestOfTheLord;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Lord (232)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00232_TestOfTheLord implements Script {
    // NPCs
    private static final int SEER_SOMAK = 30510;
    private static final int SEER_MANAKIA = 30515;
    private static final int TRADER_JAKAL = 30558;
    private static final int BLACKSMITH_SUMARI = 30564;
    private static final int FLAME_LORD_KAKAI = 30565;
    private static final int ATUBA_CHIEF_VARKEES = 30566;
    private static final int NERUGA_CHIEF_TANTUS = 30567;
    private static final int URUTU_CHIEF_HATOS = 30568;
    private static final int DUDA_MARA_CHIEF_TAKUNA = 30641;
    private static final int GANDI_CHIEF_CHIANTA = 30642;
    private static final int FIRST_ORC = 30643;
    private static final int ANCESTOR_MARTANKUS = 30649;

    // Items
    private static final int BONE_ARROW = 1341;
    private static final int ORDEAL_NECKLACE = 3391;
    private static final int VARKEES_CHARM = 3392;
    private static final int TANTUS_CHARM = 3393;
    private static final int HATOS_CHARM = 3394;
    private static final int TAKUNA_CHARM = 3395;
    private static final int CHIANTA_CHARM = 3396;
    private static final int MANAKIAS_ORDERS = 3397;
    private static final int BREKA_ORC_FANG = 3398;
    private static final int MANAKIAS_AMULET = 3399;
    private static final int HUGE_ORC_FANG = 3400;
    private static final int SUMARIS_LETTER = 3401;
    private static final int URUTU_BLADE = 3402;
    private static final int TIMAK_ORC_SKULL = 3403;
    private static final int SWORD_INTO_SKULL = 3404;
    private static final int NERUGA_AXE_BLADE = 3405;
    private static final int AXE_OF_CEREMONY = 3406;
    private static final int MARSH_SPIDER_FEELER = 3407;
    private static final int MARSH_SPIDER_FEET = 3408;
    private static final int HANDIWORK_SPIDER_BROOCH = 3409;
    private static final int ENCHANTED_MONSTER_CORNEA = 3410;
    private static final int MONSTER_EYE_WOODCARVING = 3411;
    private static final int BEAR_FANG_NECKLACE = 3412;
    private static final int MARTANKUS_CHARM = 3413;
    private static final int RAGNA_ORC_HEAD = 3414;
    private static final int RAGNA_CHIEF_NOTICE = 3415;
    private static final int IMMORTAL_FLAME = 3416;

    // Reward
    private static final int MARK_OF_LORD = 3390;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int MARSH_SPIDER = 20233;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int ENCHANTED_MONSTEREYE = 20564;
    private static final int TIMAK_ORC = 20583;
    private static final int TIMAK_ORC_ARCHER = 20584;
    private static final int TIMAK_ORC_SOLDIER = 20585;
    private static final int TIMAK_ORC_WARRIOR = 20586;
    private static final int TIMAK_ORC_SHAMAN = 20587;
    private static final int TIMAK_ORC_OVERLORD = 20588;
    private static final int RAGNA_ORC_OVERLORD = 20778;
    private static final int RAGNA_ORC_SEER = 20779;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int PRICE_OF_THE_BLADE = 1_000;
    private static final int ARROWS = 1_000;
    private static final int FANGS = 20;
    private static final int SKULLS = 10;
    private static final int FEELERS = 10;
    private static final int FEET = 10;
    private static final int CORNEAS = 20;
    private static final Duration STAY_OF_THE_FIRST_ORC = Duration.ofSeconds(10);

    // Locations
    private static final Location FIRST_ORC_SPAWN = new Location(21036, -107690, -3038);

    private static final int COLLECT_THE_TOTEMS = 1;
    private static final int RETURN_TO_KAKAI = 2;
    private static final int MEET_MARTANKUS = 3;
    private static final int KILL_THE_RAGNA_ORCS = 4;
    private static final int RETURN_TO_MARTANKUS = 5;
    private static final int MEET_THE_FIRST_ORC = 6;
    private static final int BRING_THE_FLAME = 7;

    private static final List<Tribe> TRIBES = List.of(
            Tribe.builder()
                    .chief(ATUBA_CHIEF_VARKEES)
                    .charm(VARKEES_CHARM)
                    .totem(HUGE_ORC_FANG)
                    .materials(List.of(Items.item(MANAKIAS_AMULET, 1)))
                    .build(),
            Tribe.builder()
                    .chief(NERUGA_CHIEF_TANTUS)
                    .charm(TANTUS_CHARM)
                    .totem(AXE_OF_CEREMONY)
                    .materials(List.of(Items.item(NERUGA_AXE_BLADE, 1), Items.item(BONE_ARROW, ARROWS)))
                    .build(),
            Tribe.builder()
                    .chief(URUTU_CHIEF_HATOS)
                    .charm(HATOS_CHARM)
                    .totem(SWORD_INTO_SKULL)
                    .materials(List.of(Items.item(URUTU_BLADE, 1), Items.item(TIMAK_ORC_SKULL, SKULLS)))
                    .build(),
            Tribe.builder()
                    .chief(DUDA_MARA_CHIEF_TAKUNA)
                    .charm(TAKUNA_CHARM)
                    .totem(HANDIWORK_SPIDER_BROOCH)
                    .materials(List.of(Items.item(MARSH_SPIDER_FEELER, FEELERS), Items.item(MARSH_SPIDER_FEET, FEET)))
                    .build(),
            Tribe.builder()
                    .chief(GANDI_CHIEF_CHIANTA)
                    .charm(CHIANTA_CHARM)
                    .totem(MONSTER_EYE_WOODCARVING)
                    .materials(List.of(Items.item(ENCHANTED_MONSTER_CORNEA, CORNEAS)))
                    .build());

    private static final List<ItemHolder> TOTEMS =
            TRIBES.stream().map(tribe -> Items.item(tribe.totem(), 1)).toList();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** The First Orc Martankus has conjured. */
    private final ScriptState<CalledNpc> spirits = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /**
     * @param charm shows that the player has taken the test of the chief
     * @param totem what the chief makes of the materials
     */
    @Builder(toBuilder = true)
    private record Tribe(int chief, int charm, int totem, List<ItemHolder> materials) {
        String page(String number) {
            return chief + "-" + number + ".html";
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 232)
                .items(
                        ORDEAL_NECKLACE,
                        VARKEES_CHARM,
                        TANTUS_CHARM,
                        HATOS_CHARM,
                        TAKUNA_CHARM,
                        CHIANTA_CHARM,
                        MANAKIAS_ORDERS,
                        BREKA_ORC_FANG,
                        MANAKIAS_AMULET,
                        HUGE_ORC_FANG,
                        SUMARIS_LETTER,
                        URUTU_BLADE,
                        TIMAK_ORC_SKULL,
                        SWORD_INTO_SKULL,
                        NERUGA_AXE_BLADE,
                        AXE_OF_CEREMONY,
                        MARSH_SPIDER_FEELER,
                        MARSH_SPIDER_FEET,
                        HANDIWORK_SPIDER_BROOCH,
                        ENCHANTED_MONSTER_CORNEA,
                        MONSTER_EYE_WOODCARVING,
                        BEAR_FANG_NECKLACE,
                        MARTANKUS_CHARM,
                        RAGNA_ORC_HEAD,
                        RAGNA_CHIEF_NOTICE,
                        IMMORTAL_FLAME);

        registerKakai(quest);
        for (Tribe tribe : TRIBES) {
            quest.talk(tribe.chief())
                    .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                    .run(talk -> talkToAChief(talk, tribe));
            quest.link(tribe.chief(), tribe.page("02"))
                    .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                    .run(click -> takeTheTest(click, tribe));
        }
        registerTheMaterials(quest);
        registerTheAncestors(quest);
    }

    private void registerKakai(QuestRegistration quest) {
        quest.start(FLAME_LORD_KAKAI)
                .requires(player -> player.getRace() == Race.ORC, "30565-01.html")
                .requires(player -> player.getPlayerClass() == PlayerClass.ORC_SHAMAN, "30565-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30565-03.html")
                .offer("30565-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(FLAME_LORD_KAKAI)
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .run(talk -> talk.open(hasAllTotems(talk.player()) ? "30565-07.html" : "30565-06.html"));
        quest.link(FLAME_LORD_KAKAI, "30565-05a.html")
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .open();
        quest.link(FLAME_LORD_KAKAI, "30565-08.html").atStep(RETURN_TO_KAKAI).run(this::handOverTheTotems);
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_MARTANKUS).open("30565-09.html");
        quest.giveAgain(items, FLAME_LORD_KAKAI, BEAR_FANG_NECKLACE, MEET_MARTANKUS);
        quest.talk(FLAME_LORD_KAKAI)
                .atStep(KILL_THE_RAGNA_ORCS, RETURN_TO_MARTANKUS)
                .open("30565-10.html");
        quest.talk(FLAME_LORD_KAKAI).atStep(MEET_THE_FIRST_ORC, BRING_THE_FLAME).run(this::reward);
    }

    private void registerTheMaterials(QuestRegistration quest) {
        quest.talk(SEER_MANAKIA).atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI).run(this::talkToManakia);
        hunt(quest, MANAKIAS_ORDERS, BREKA_ORC_FANG, 2, FANGS, BREKA_ORC_SHAMAN, BREKA_ORC_OVERLORD);

        quest.talk(TRADER_JAKAL).atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI).run(this::talkToJakal);
        quest.link(TRADER_JAKAL, "30558-02.html")
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .run(this::buyTheBlade);
        quest.link(TRADER_JAKAL, "30558-03a.html")
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .open();

        quest.talk(BLACKSMITH_SUMARI)
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .run(this::talkToSumari);
        quest.talk(SEER_SOMAK).atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI).run(this::talkToSomak);
        hunt(
                quest,
                HATOS_CHARM,
                TIMAK_ORC_SKULL,
                1,
                SKULLS,
                TIMAK_ORC,
                TIMAK_ORC_ARCHER,
                TIMAK_ORC_SOLDIER,
                TIMAK_ORC_WARRIOR,
                TIMAK_ORC_SHAMAN,
                TIMAK_ORC_OVERLORD);

        quest.kill(MARSH_SPIDER)
                .atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI)
                .byKiller()
                .run(this::cutUpASpider);
        hunt(quest, CHIANTA_CHARM, ENCHANTED_MONSTER_CORNEA, 1, CORNEAS, ENCHANTED_MONSTEREYE);
    }

    /** @param order what a player holds who has been sent on this hunt */
    private void hunt(QuestRegistration quest, int order, int trophy, int count, int limit, int... prey) {
        quest.kill(prey).atStep(COLLECT_THE_TOTEMS, RETURN_TO_KAKAI).byKiller().run(kill -> {
            if (items.has(kill.player(), order)) {
                items.collect(kill.player(), kill.npc(), trophy, count, limit);
            }
        });
    }

    private void registerTheAncestors(QuestRegistration quest) {
        quest.talk(ANCESTOR_MARTANKUS).atStep(MEET_MARTANKUS).open("30649-01.html");
        quest.link(ANCESTOR_MARTANKUS, "30649-02.html", "30649-03.html")
                .atStep(MEET_MARTANKUS)
                .open();
        quest.link(ANCESTOR_MARTANKUS, "30649-04.html").atStep(MEET_MARTANKUS).run(this::takeTheTestOfTheLord);
        quest.kill(RAGNA_ORC_OVERLORD, RAGNA_ORC_SEER)
                .atStep(KILL_THE_RAGNA_ORCS, RETURN_TO_MARTANKUS)
                .byKiller()
                .run(this::punishATraitor);
        quest.talk(ANCESTOR_MARTANKUS)
                .atStep(KILL_THE_RAGNA_ORCS, RETURN_TO_MARTANKUS)
                .run(this::showTheHead);
        quest.link(ANCESTOR_MARTANKUS, "30649-07.html")
                .atStep(MEET_THE_FIRST_ORC, BRING_THE_FLAME)
                .run(click -> {
                    conjureTheFirstOrc(click.npc(), click.player());
                    click.open("30649-07.html");
                });
        quest.talk(ANCESTOR_MARTANKUS)
                .atStep(MEET_THE_FIRST_ORC, BRING_THE_FLAME)
                .run(talk -> {
                    conjureTheFirstOrc(talk.npc(), talk.player());
                    talk.open("30649-08.html");
                });
        quest.giveAgain(items, ANCESTOR_MARTANKUS, IMMORTAL_FLAME, MEET_THE_FIRST_ORC, BRING_THE_FLAME);

        quest.talk(FIRST_ORC).atStep(MEET_THE_FIRST_ORC, BRING_THE_FLAME).run(talk -> {
            talk.progress().advanceTo(BRING_THE_FLAME);
            talk.open("30643-01.html");
        });
        quest.link(FIRST_ORC, "30643-02.html", "30643-03.html")
                .atStep(BRING_THE_FLAME)
                .open();
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, ORDEAL_NECKLACE, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 92);
            SecondClassDiamonds.given(player);
            click.open("30565-05b.htm");
        } else {
            click.open("30565-05.htm");
        }
    }

    private void talkToAChief(QuestTalk talk, Tribe tribe) {
        final Player player = talk.player();
        if (items.has(player, tribe.totem())) {
            talk.open(tribe.page("05"));
        } else if (!items.has(player, tribe.charm())) {
            talk.open(tribe.page("01"));
        } else if (items.take(player, tribe.materials())) {
            items.takeAll(player, tribe.charm());
            items.give(player, tribe.totem(), 1);
            if (hasAllTotems(player)) {
                talk.progress().advanceTo(RETURN_TO_KAKAI);
            }
            talk.open(tribe.page("04"));
        } else {
            talk.open(tribe.page("03"));
        }
    }

    private void takeTheTest(QuestClick click, Tribe tribe) {
        final Player player = click.player();
        if (items.has(player, tribe.totem()) || items.has(player, tribe.charm())) {
            click.openNothingHere();
            return;
        }

        items.give(player, tribe.charm(), 1);
        click.open(tribe.page("02"));
    }

    private void talkToManakia(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, HUGE_ORC_FANG)) {
            talk.open("30515-05.html");
        } else if (!items.has(player, VARKEES_CHARM)) {
            talk.openNothingHere();
        } else if (items.has(player, MANAKIAS_AMULET)) {
            talk.open("30515-04.html");
        } else if (!items.has(player, MANAKIAS_ORDERS)) {
            items.give(player, MANAKIAS_ORDERS, 1);
            talk.open("30515-01.html");
        } else if (items.take(player, BREKA_ORC_FANG, FANGS)) {
            items.takeAll(player, MANAKIAS_ORDERS);
            items.give(player, MANAKIAS_AMULET, 1);
            talk.open("30515-03.html");
        } else {
            talk.open("30515-02.html");
        }
    }

    private void talkToJakal(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, AXE_OF_CEREMONY)) {
            talk.open("30558-05.html");
        } else if (!items.has(player, TANTUS_CHARM)) {
            talk.openNothingHere();
        } else if (items.has(player, NERUGA_AXE_BLADE)) {
            talk.open("30558-04.html");
        } else {
            talk.open(
                    items.count(player, Inventory.ADENA_ID) >= PRICE_OF_THE_BLADE ? "30558-01.html" : "30558-03.html");
        }
    }

    private void buyTheBlade(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, TANTUS_CHARM) || items.has(player, NERUGA_AXE_BLADE)) {
            click.openNothingHere();
        } else if (items.take(player, Inventory.ADENA_ID, PRICE_OF_THE_BLADE)) {
            items.give(player, NERUGA_AXE_BLADE, 1);
            click.open("30558-02.html");
        } else {
            click.open("30558-03a.html");
        }
    }

    private void talkToSumari(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SWORD_INTO_SKULL)) {
            talk.open("30564-04.html");
        } else if (!items.has(player, HATOS_CHARM)) {
            talk.openNothingHere();
        } else if (items.has(player, URUTU_BLADE)) {
            talk.open("30564-03.html");
        } else if (items.has(player, SUMARIS_LETTER)) {
            talk.open("30564-02.html");
        } else {
            items.give(player, SUMARIS_LETTER, 1);
            talk.open("30564-01.html");
        }
    }

    private void talkToSomak(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SWORD_INTO_SKULL)) {
            talk.open("30510-03.html");
        } else if (!items.has(player, HATOS_CHARM)) {
            talk.openNothingHere();
        } else if (items.has(player, URUTU_BLADE)) {
            talk.open("30510-02.html");
        } else if (items.take(player, SUMARIS_LETTER, 1)) {
            items.give(player, URUTU_BLADE, 1);
            talk.open("30510-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void cutUpASpider(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, TAKUNA_CHARM)) {
            return;
        }

        if (items.count(player, MARSH_SPIDER_FEELER) < FEELERS) {
            items.collect(player, kill.npc(), MARSH_SPIDER_FEELER, 2, FEELERS);
        } else {
            items.collect(player, kill.npc(), MARSH_SPIDER_FEET, 2, FEET);
        }
    }

    private void handOverTheTotems(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, TOTEMS)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, ORDEAL_NECKLACE);
        items.give(player, BEAR_FANG_NECKLACE, 1);
        click.progress().advanceTo(MEET_MARTANKUS);
        click.open("30565-08.html");
    }

    private void takeTheTestOfTheLord(QuestClick click) {
        if (!items.take(click.player(), BEAR_FANG_NECKLACE, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), MARTANKUS_CHARM, 1);
        click.progress().advanceTo(KILL_THE_RAGNA_ORCS);
        click.open("30649-04.html");
    }

    private void punishATraitor(QuestKill kill) {
        final Player player = kill.player();
        final int trophy = items.has(player, RAGNA_CHIEF_NOTICE) ? RAGNA_ORC_HEAD : RAGNA_CHIEF_NOTICE;
        if (items.has(player, trophy)) {
            return;
        }

        items.give(player, trophy, 1);
        if (items.hasAll(player, RAGNA_CHIEF_NOTICE, RAGNA_ORC_HEAD)) {
            kill.progress().advanceTo(RETURN_TO_MARTANKUS);
        } else {
            quests.playMilestone(player);
        }
    }

    private void showTheHead(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, List.of(Items.item(RAGNA_CHIEF_NOTICE, 1), Items.item(RAGNA_ORC_HEAD, 1)))) {
            talk.open("30649-05.html");
            return;
        }

        items.takeAll(player, MARTANKUS_CHARM);
        items.give(player, IMMORTAL_FLAME, 1);
        talk.progress().advanceTo(MEET_THE_FIRST_ORC);
        talk.open("30649-06.html");
    }

    private void conjureTheFirstOrc(Npc martankus, Player player) {
        final CalledNpc spirit = spirits.of(martankus);
        if (!spirit.isThere()) {
            final Npc firstOrc = spawns.spawn(FIRST_ORC, FIRST_ORC_SPAWN);
            spirit.set(firstOrc, player);
            timers.with(firstOrc).after(STAY_OF_THE_FIRST_ORC, () -> spawns.despawn(firstOrc));
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, IMMORTAL_FLAME)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 161_806);
        items.give(player, MARK_OF_LORD, 1);
        quests.rewardExperience(player, 894_888, 61_408);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30565-11.html");
    }

    private boolean hasAllTotems(Player player) {
        return TOTEMS.stream().allMatch(totem -> items.has(player, totem.getId()));
    }
}
