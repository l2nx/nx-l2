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
package app.l2nx.highfive.scripts.quests.Q00216_TrialOfTheGuildsman;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Trial Of The Guildsman (216)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00216_TrialOfTheGuildsman implements Script {
    // NPCs
    private static final int WAREHOUSE_KEEPER_VALKON = 30103;
    private static final int WAREHOUSE_KEEPER_NORMAN = 30210;
    private static final int BLACKSMITH_ALTRAN = 30283;
    private static final int BLACKSMITH_PINTER = 30298;
    private static final int BLACKSMITH_DUNING = 30688;

    // Items
    private static final int RECIPE_JOURNEYMAN_RING = 3024;
    private static final int RECIPE_AMBER_BEAD = 3025;
    private static final int VALKONS_RECOMMENDATION = 3120;
    private static final int MANDRAGORA_BERRY = 3121;
    private static final int ALLTRANS_INSTRUCTIONS = 3122;
    private static final int ALLTRANS_1ST_RECOMMENDATION = 3123;
    private static final int ALLTRANS_2ND_RECOMMENDATION = 3124;
    private static final int NORMANS_INSTRUCTIONS = 3125;
    private static final int NORMANS_RECEIPT = 3126;
    private static final int DUNINGS_INSTRUCTIONS = 3127;
    private static final int DUNINGS_KEY = 3128;
    private static final int NORMANS_LIST = 3129;
    private static final int GRAY_BONE_POWDER = 3130;
    private static final int GRANITE_WHETSTONE = 3131;
    private static final int RED_PIGMENT = 3132;
    private static final int BRAIDED_YARN = 3133;
    private static final int JOURNEYMAN_GEM = 3134;
    private static final int PINTERS_INSTRUCTIONS = 3135;
    private static final int AMBER_BEAD = 3136;
    private static final int AMBER_LUMP = 3137;
    private static final int JOURNEYMAN_DECO_BEADS = 3138;
    private static final int JOURNEYMAN_RING = 3139;
    private static final int[] MATERIALS = {GRAY_BONE_POWDER, GRANITE_WHETSTONE, RED_PIGMENT, BRAIDED_YARN};

    // Reward
    private static final int MARK_OF_GUILDSMAN = 3119;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monsters
    private static final int ANT = 20079;
    private static final int ANT_CAPTAIN = 20080;
    private static final int ANT_OVERSEER = 20081;
    private static final int GRANITE_GOLEM = 20083;
    private static final int MANDRAGORA_SPROUT1 = 20154;
    private static final int MANDRAGORA_SAPLONG = 20155;
    private static final int MANDRAGORA_BLOSSOM = 20156;
    private static final int SILENOS = 20168;
    private static final int STRAIN = 20200;
    private static final int GHOUL = 20201;
    private static final int DEAD_SEEKER = 20202;
    private static final int MANDRAGORA_SPROUT2 = 20223;
    private static final int BREKA_ORC = 20267;
    private static final int BREKA_ORC_ARCHER = 20268;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int BREKA_ORC_WARRIOR = 20271;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int FEE = 2000;
    private static final int KEYS = 30;
    private static final int PIECES = 70;
    private static final int RINGS = 7;
    private static final int BEADS_OF_AN_ANT = 5;
    private static final int BEADS_OF_A_SPOILED_ANT = 10;
    private static final double CHANCE_OF_A_LUMP = 0.5;
    private static final int NO_LIMIT = 0;
    private static final int KILLER_LOTS = 2;

    private static final int MEET_ALTRAN = 1;
    private static final int ASK_VALKON_FOR_HELP = 2;
    private static final int FIND_A_BERRY = 3;
    private static final int GIVE_THE_BERRY = 4;
    /** Norman and Pinter are visited in any order; what the player holds tells how far each of the two is. */
    private static final int GET_GEMS_AND_BEADS = 5;

    private static final int MAKE_THE_RINGS = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 216)
                .items(
                        RECIPE_JOURNEYMAN_RING,
                        RECIPE_AMBER_BEAD,
                        VALKONS_RECOMMENDATION,
                        MANDRAGORA_BERRY,
                        ALLTRANS_INSTRUCTIONS,
                        ALLTRANS_1ST_RECOMMENDATION,
                        ALLTRANS_2ND_RECOMMENDATION,
                        NORMANS_INSTRUCTIONS,
                        NORMANS_RECEIPT,
                        DUNINGS_INSTRUCTIONS,
                        DUNINGS_KEY,
                        NORMANS_LIST,
                        GRAY_BONE_POWDER,
                        GRANITE_WHETSTONE,
                        RED_PIGMENT,
                        BRAIDED_YARN,
                        JOURNEYMAN_GEM,
                        PINTERS_INSTRUCTIONS,
                        AMBER_BEAD,
                        AMBER_LUMP,
                        JOURNEYMAN_DECO_BEADS,
                        JOURNEYMAN_RING);

        registerValkon(quest);
        registerAltran(quest);
        registerNorman(quest);
        registerPinter(quest);

        quest.talk(BLACKSMITH_DUNING).atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS).run(this::talkAboutTheKeys);
        quest.link(BLACKSMITH_DUNING, "30688-02.html")
                .atStep(GET_GEMS_AND_BEADS)
                .run(this::showTheReceipt);

        registerTheHunt(quest);
    }

    private void registerValkon(QuestRegistration quest) {
        quest.start(WAREHOUSE_KEEPER_VALKON)
                .requires(
                        player -> (player.getPlayerClass() == PlayerClass.ARTISAN)
                                || (player.getPlayerClass() == PlayerClass.SCAVENGER),
                        "30103-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30103-02.html")
                .offer("30103-03.htm")
                .requires(click -> items.count(click.player(), Inventory.ADENA_ID) >= FEE, "30103-05b.htm")
                .pages("30103-04.htm", "30103-05.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(WAREHOUSE_KEEPER_VALKON)
                .atStep(MEET_ALTRAN, ASK_VALKON_FOR_HELP, FIND_A_BERRY, GIVE_THE_BERRY)
                .run(this::askForHelp);
        quest.link(
                        WAREHOUSE_KEEPER_VALKON,
                        "30103-06a.html",
                        "30103-06b.html",
                        "30103-06c.html",
                        "30103-07a.html",
                        "30103-07b.html",
                        "30103-07c.html")
                .atStep(MEET_ALTRAN, ASK_VALKON_FOR_HELP, FIND_A_BERRY, GIVE_THE_BERRY)
                .open();
        quest.talk(WAREHOUSE_KEEPER_VALKON)
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .run(talk -> talk.open(hasTheRings(talk.player()) ? "30103-09.html" : "30103-08.html"));
        quest.link(WAREHOUSE_KEEPER_VALKON, "30103-09a.html")
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .run(this::rewardTheFaithful);
        quest.link(WAREHOUSE_KEEPER_VALKON, "30103-09b.html")
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .run(this::rewardTheCynic);
    }

    private void registerAltran(QuestRegistration quest) {
        quest.talk(BLACKSMITH_ALTRAN)
                .atStep(MEET_ALTRAN, ASK_VALKON_FOR_HELP, FIND_A_BERRY, GIVE_THE_BERRY)
                .run(this::meetAltran);
        // An older version set characters who held the berry back to the search for it.
        quest.link(BLACKSMITH_ALTRAN, "30283-03.html")
                .atStep(FIND_A_BERRY, GIVE_THE_BERRY)
                .run(this::giveTheBerry);
        quest.talk(BLACKSMITH_ALTRAN)
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .run(talk -> talk.open(hasTheRings(talk.player()) ? "30283-05.html" : "30283-04.html"));
        quest.link(BLACKSMITH_ALTRAN, "30283-03a.html", "30283-03b.html", "30283-04.html")
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .open();
    }

    private void registerNorman(QuestRegistration quest) {
        quest.talk(WAREHOUSE_KEEPER_NORMAN)
                .atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS)
                .run(this::talkAboutTheGems);
        quest.link(
                        WAREHOUSE_KEEPER_NORMAN,
                        "30210-02.html",
                        "30210-03.html",
                        "30210-08.html",
                        "30210-09.html",
                        "30210-11a.html")
                .atStep(GET_GEMS_AND_BEADS)
                .open();
        quest.link(WAREHOUSE_KEEPER_NORMAN, "30210-04.html")
                .atStep(GET_GEMS_AND_BEADS)
                .run(this::promiseToFetchTheKeys);
        quest.link(WAREHOUSE_KEEPER_NORMAN, "30210-10.html")
                .atStep(GET_GEMS_AND_BEADS)
                .run(this::bringTheKeys);
    }

    private void registerPinter(QuestRegistration quest) {
        quest.talk(BLACKSMITH_PINTER).atStep(GET_GEMS_AND_BEADS, MAKE_THE_RINGS).run(this::talkAboutTheDecoBeads);
        quest.link(BLACKSMITH_PINTER, "30298-03.html", "30298-05a.html")
                .atStep(GET_GEMS_AND_BEADS)
                .open();
        quest.link(BLACKSMITH_PINTER, "30298-04.html")
                .atStep(GET_GEMS_AND_BEADS)
                .run(this::promiseToFindBeads);
    }

    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(MANDRAGORA_SPROUT1, MANDRAGORA_SAPLONG, MANDRAGORA_BLOSSOM, MANDRAGORA_SPROUT2)
                .atStep(MEET_ALTRAN, ASK_VALKON_FOR_HELP, FIND_A_BERRY, GIVE_THE_BERRY)
                .byKiller()
                .run(this::pickABerry);
        quest.kill(BREKA_ORC, BREKA_ORC_ARCHER, BREKA_ORC_SHAMAN, BREKA_ORC_OVERLORD, BREKA_ORC_WARRIOR)
                .atStep(GET_GEMS_AND_BEADS)
                .byRandomMemberWithKillerLots(KILLER_LOTS, player -> items.has(player, DUNINGS_INSTRUCTIONS))
                .run(this::findAKey);
        quest.kill(ANT, ANT_CAPTAIN, ANT_OVERSEER)
                .atStep(GET_GEMS_AND_BEADS)
                .byRandomMemberWithKillerLots(
                        KILLER_LOTS, player -> needs(player, AMBER_BEAD) && items.has(player, PINTERS_INSTRUCTIONS))
                .run(this::collectAmber);

        huntForMaterial(quest, GRANITE_WHETSTONE, 7, GRANITE_GOLEM);
        huntForMaterial(quest, BRAIDED_YARN, 10, SILENOS);
        huntForMaterial(quest, GRAY_BONE_POWDER, 5, STRAIN, GHOUL);
        huntForMaterial(quest, RED_PIGMENT, 7, DEAD_SEEKER);
    }

    private void huntForMaterial(QuestRegistration quest, int material, int count, int... prey) {
        quest.kill(prey)
                .atStep(GET_GEMS_AND_BEADS)
                .byRandomMemberWithKillerLots(
                        KILLER_LOTS, player -> needs(player, material) && items.has(player, NORMANS_LIST))
                .run(kill -> items.collect(kill.player(), kill.npc(), material, count, PIECES));
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.take(player, Inventory.ADENA_ID, FEE);
        items.give(player, VALKONS_RECOMMENDATION, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 85);
            click.open("30103-06d.htm");
        } else {
            click.open("30103-06.htm");
        }
    }

    private void askForHelp(QuestTalk talk) {
        if (talk.progress().isAtStep(MEET_ALTRAN, ASK_VALKON_FOR_HELP)) {
            talk.progress().advanceTo(FIND_A_BERRY);
        }
        talk.open("30103-07.html");
    }

    private void meetAltran(QuestTalk talk) {
        if (items.has(talk.player(), MANDRAGORA_BERRY)) {
            talk.open("30283-02.html");
            return;
        }

        if (talk.progress().isAtStep(MEET_ALTRAN)) {
            talk.progress().advanceTo(ASK_VALKON_FOR_HELP);
        }
        talk.open("30283-01.html");
    }

    private void pickABerry(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MANDRAGORA_BERRY, 1, 1)) {
            kill.progress().advanceQuietlyTo(GIVE_THE_BERRY);
        }
    }

    private void giveTheBerry(QuestClick click) {
        final Player player = click.player();
        if (items.take(player, List.of(Items.item(VALKONS_RECOMMENDATION, 1), Items.item(MANDRAGORA_BERRY, 1)))) {
            items.give(player, RECIPE_JOURNEYMAN_RING, 1);
            items.give(player, ALLTRANS_INSTRUCTIONS, 1);
            items.give(player, ALLTRANS_1ST_RECOMMENDATION, 1);
            items.give(player, ALLTRANS_2ND_RECOMMENDATION, 1);
            click.progress().advanceTo(GET_GEMS_AND_BEADS);
            click.open("30283-03.html");
        }
    }

    private void talkAboutTheGems(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, ALLTRANS_1ST_RECOMMENDATION)) {
            talk.open("30210-01.html");
        } else if (items.has(player, NORMANS_INSTRUCTIONS)) {
            talkAboutTheLocks(talk);
        } else if (items.has(player, NORMANS_LIST)) {
            bringTheMaterials(talk);
        } else if (items.has(player, JOURNEYMAN_GEM) || items.has(player, JOURNEYMAN_RING)) {
            talk.open("30210-13.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkAboutTheLocks(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, NORMANS_RECEIPT)) {
            talk.open("30210-05.html");
        } else if (items.has(player, DUNINGS_INSTRUCTIONS)) {
            talk.open("30210-06.html");
        } else if (items.count(player, DUNINGS_KEY) >= KEYS) {
            talk.open("30210-07.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void bringTheMaterials(QuestTalk talk) {
        final Player player = talk.player();
        if (Arrays.stream(MATERIALS).anyMatch(material -> needs(player, material))) {
            talk.open("30210-11.html");
            return;
        }

        items.takeAll(player, NORMANS_LIST);
        items.takeAll(player, MATERIALS);
        items.give(player, JOURNEYMAN_GEM, RINGS);
        if (items.count(player, JOURNEYMAN_DECO_BEADS) >= RINGS) {
            talk.progress().advanceTo(MAKE_THE_RINGS);
        }
        talk.open("30210-12.html");
    }

    private void promiseToFetchTheKeys(QuestClick click) {
        if (items.take(click.player(), ALLTRANS_1ST_RECOMMENDATION, 1)) {
            items.give(click.player(), NORMANS_INSTRUCTIONS, 1);
            items.give(click.player(), NORMANS_RECEIPT, 1);
            click.open("30210-04.html");
        }
    }

    private void bringTheKeys(QuestClick click) {
        final Player player = click.player();
        if ((items.count(player, DUNINGS_KEY) >= KEYS) && items.take(player, NORMANS_INSTRUCTIONS, 1)) {
            items.takeAll(player, DUNINGS_KEY);
            items.give(player, NORMANS_LIST, 1);
            click.open("30210-10.html");
        }
    }

    private void talkAboutTheKeys(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, NORMANS_INSTRUCTIONS)) {
            if (items.has(player, NORMANS_RECEIPT)) {
                talk.open("30688-01.html");
            } else if (items.has(player, DUNINGS_INSTRUCTIONS)) {
                talk.open("30688-03.html");
            } else if (items.count(player, DUNINGS_KEY) >= KEYS) {
                talk.open("30688-04.html");
            } else {
                talk.openNothingHere();
            }
        } else if (items.has(player, ALLTRANS_1ST_RECOMMENDATION)) {
            // Not sent by Norman yet: there are no keys to thank for.
            talk.openNothingHere();
        } else {
            talk.open("30688-05.html");
        }
    }

    private void showTheReceipt(QuestClick click) {
        if (items.take(click.player(), NORMANS_RECEIPT, 1)) {
            items.give(click.player(), DUNINGS_INSTRUCTIONS, 1);
            click.open("30688-02.html");
        }
    }

    private void findAKey(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), DUNINGS_KEY, 1, KEYS)) {
            items.takeAll(kill.player(), DUNINGS_INSTRUCTIONS);
        }
    }

    private void talkAboutTheDecoBeads(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, ALLTRANS_2ND_RECOMMENDATION)) {
            talk.open("30298-02.html");
        } else if (items.has(player, PINTERS_INSTRUCTIONS)) {
            bringTheBeads(talk);
        } else if (items.has(player, JOURNEYMAN_DECO_BEADS) || items.has(player, JOURNEYMAN_RING)) {
            talk.open("30298-08.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void promiseToFindBeads(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, ALLTRANS_2ND_RECOMMENDATION, 1)) {
            return;
        }

        items.give(player, PINTERS_INSTRUCTIONS, 1);
        if (player.getPlayerClass() == PlayerClass.SCAVENGER) {
            click.open("30298-04.html");
        } else {
            items.give(player, RECIPE_AMBER_BEAD, 1);
            click.open("30298-05.html");
        }
    }

    private void bringTheBeads(QuestTalk talk) {
        final Player player = talk.player();
        if (needs(player, AMBER_BEAD)) {
            talk.open("30298-06.html");
            return;
        }

        items.takeAll(player, RECIPE_AMBER_BEAD, PINTERS_INSTRUCTIONS, AMBER_BEAD, AMBER_LUMP);
        items.give(player, JOURNEYMAN_DECO_BEADS, RINGS);
        if (items.count(player, JOURNEYMAN_GEM) >= RINGS) {
            talk.progress().advanceTo(MAKE_THE_RINGS);
        }
        talk.open("30298-07.html");
    }

    /** An artisan also finds lumps to make beads of, a scavenger gets more beads from an ant they have spoiled. */
    private void collectAmber(QuestKill kill) {
        final Player player = kill.player();
        final PlayerClass playerClass = player.getPlayerClass();
        if ((playerClass == PlayerClass.ARTISAN)
                && items.collect(player, kill.npc(), AMBER_LUMP, 1, 1, NO_LIMIT, CHANCE_OF_A_LUMP, false)) {
            quests.playMilestone(player);
        }

        final boolean spoiled =
                (playerClass == PlayerClass.SCAVENGER) && kill.npc().isSweepActive();
        items.collect(player, kill.npc(), AMBER_BEAD, spoiled ? BEADS_OF_A_SPOILED_ANT : BEADS_OF_AN_ANT, PIECES);
    }

    private void rewardTheFaithful(QuestClick click) {
        if (hasTheRings(click.player())) {
            items.rewardAdena(click.player(), 187_606);
            quests.rewardExperience(click.player(), 1_029_478, 66_768);
            finish(click);
            click.open("30103-09a.html");
        }
    }

    private void rewardTheCynic(QuestClick click) {
        if (hasTheRings(click.player())) {
            items.rewardAdena(click.player(), 93_803);
            quests.rewardExperience(click.player(), 514_739, 33_384);
            finish(click);
            click.open("30103-09b.html");
        }
    }

    private void finish(QuestClick click) {
        items.give(click.player(), MARK_OF_GUILDSMAN, 1);
        click.progress().finish();
        quests.celebrate(click.player());
    }

    private boolean needs(Player player, int piece) {
        return items.count(player, piece) < PIECES;
    }

    private boolean hasTheRings(Player player) {
        return items.count(player, JOURNEYMAN_RING) >= RINGS;
    }
}
