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
package app.l2nx.highfive.scripts.quests.Q00213_TrialOfTheSeeker;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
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
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Trial Of The Seeker (213)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00213_TrialOfTheSeeker implements Script {
    // NPCs
    private static final int MASTER_TERRY = 30064;
    private static final int MASTER_DUFNER = 30106;
    private static final int BLACKSMITH_BRUNON = 30526;
    private static final int TRADER_VIKTOR = 30684;
    private static final int MAGISTER_MARINA = 30715;

    // Items
    private static final int DUFNERS_LETTER = 2647;
    private static final int TERRYS_1ST_ORDER = 2648;
    private static final int TERRYS_2ND_ORDER = 2649;
    private static final int TERRYS_LETTER = 2650;
    private static final int VIKTORS_LETTER = 2651;
    private static final int HAWKEYES_LETTER = 2652;
    private static final int MYSTERIOUS_SPIRIT_ORE = 2653;
    private static final int OL_MAHUM_SPIRIT_ORE = 2654;
    private static final int TUREK_SPIRIT_ORE = 2655;
    private static final int ANT_SPIRIT_ORE = 2656;
    private static final int TURAK_BUGBEAR_SPIRIT_ORE = 2657;
    private static final int TERRY_BOX = 2658;
    private static final int VIKTORS_REQUEST = 2659;
    private static final int MEDUSA_SCALES = 2660;
    private static final int SHILENS_SPIRIT_ORE = 2661;
    private static final int ANALYSIS_REQUEST = 2662;
    private static final int MARINAS_LETTER = 2663;
    private static final int EXPERIMENT_TOOLS = 2664;
    private static final int ANALYSIS_RESULT = 2665;
    private static final int LIST_OF_HOST = 2667;
    private static final int ABYSS_SPIRIT_ORE1 = 2668;
    private static final int ABYSS_SPIRIT_ORE2 = 2669;
    private static final int ABYSS_SPIRIT_ORE3 = 2670;
    private static final int ABYSS_SPIRIT_ORE4 = 2671;
    private static final int TERRYS_REPORT = 2672;
    private static final int[] SPIRIT_ORES = {
        OL_MAHUM_SPIRIT_ORE, TUREK_SPIRIT_ORE, ANT_SPIRIT_ORE, TURAK_BUGBEAR_SPIRIT_ORE
    };
    private static final int[] ABYSS_SPIRIT_ORES = {
        ABYSS_SPIRIT_ORE1, ABYSS_SPIRIT_ORE2, ABYSS_SPIRIT_ORE3, ABYSS_SPIRIT_ORE4
    };

    // Reward
    private static final int MARK_OF_SEEKER = 2673;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monsters
    private static final int ANT_CAPTAIN = 20080;
    private static final int ANT_WARRIOR_CAPTAIN = 20088;
    private static final int MEDUSA = 20158;
    private static final int NEER_GHOUL_BERSERKER = 20198;
    private static final int OL_MAHUM_CAPTAIN = 20211;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int TURAK_BUGBEAR_WARRIOR = 20249;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int TUREK_ORC_WARLORD = 20495;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int SCALES = 10;
    private static final double CHANCE_OF_THE_FIRST_ORE = 0.5;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.ROGUE, PlayerClass.ELVEN_SCOUT, PlayerClass.ASSASSIN);

    private static final int MEET_TERRY = 1;
    private static final int FIND_THE_FIRST_ORE = 2;
    private static final int SHOW_THE_FIRST_ORE = 3;
    private static final int FIND_FOUR_ORES = 4;
    private static final int SHOW_FOUR_ORES = 5;
    private static final int MEET_VIKTOR = 6;
    private static final int ASK_TERRY_FOR_HIS_NAME = 7;
    private static final int SHOW_HAWKEYES_LETTER = 8;
    private static final int HUNT_MEDUSAS = 9;
    private static final int BRING_THE_SCALES = 10;
    private static final int MEET_MARINA = 11;
    private static final int MEET_BRUNON = 12;
    private static final int BRING_THE_TOOLS = 13;
    private static final int BRING_THE_RESULT = 14;
    private static final int HUNT_THE_HOSTS = 15;
    private static final int BRING_THE_ABYSS_ORES = 16;
    private static final int RETURN = 17;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 213)
                .items(
                        DUFNERS_LETTER,
                        TERRYS_1ST_ORDER,
                        TERRYS_2ND_ORDER,
                        TERRYS_LETTER,
                        VIKTORS_LETTER,
                        HAWKEYES_LETTER,
                        MYSTERIOUS_SPIRIT_ORE,
                        OL_MAHUM_SPIRIT_ORE,
                        TUREK_SPIRIT_ORE,
                        ANT_SPIRIT_ORE,
                        TURAK_BUGBEAR_SPIRIT_ORE,
                        TERRY_BOX,
                        VIKTORS_REQUEST,
                        MEDUSA_SCALES,
                        SHILENS_SPIRIT_ORE,
                        ANALYSIS_REQUEST,
                        MARINAS_LETTER,
                        EXPERIMENT_TOOLS,
                        ANALYSIS_RESULT,
                        LIST_OF_HOST,
                        ABYSS_SPIRIT_ORE1,
                        ABYSS_SPIRIT_ORE2,
                        ABYSS_SPIRIT_ORE3,
                        ABYSS_SPIRIT_ORE4,
                        TERRYS_REPORT);

        registerDufner(quest);
        registerTerry(quest);
        registerViktor(quest);

        quest.talk(MAGISTER_MARINA).atStep(MEET_MARINA).open("30715-01.html");
        quest.link(MAGISTER_MARINA, "30715-02.html").atStep(MEET_MARINA).run(this::askForTheAnalysis);
        quest.talk(MAGISTER_MARINA).atStep(MEET_BRUNON).open("30715-03.html");
        quest.talk(MAGISTER_MARINA).atStep(BRING_THE_TOOLS).open("30715-04.html");
        quest.link(MAGISTER_MARINA, "30715-05.html").atStep(BRING_THE_TOOLS).run(this::bringTheTools);
        quest.talk(MAGISTER_MARINA).atStep(BRING_THE_RESULT).open("30715-06.html");

        quest.talk(BLACKSMITH_BRUNON).atStep(MEET_BRUNON).run(this::fetchTheTools);
        quest.talk(BLACKSMITH_BRUNON).atStep(BRING_THE_TOOLS).open("30526-02.html");

        registerTheHunt(quest);
    }

    private void registerDufner(QuestRegistration quest) {
        quest.start(MASTER_DUFNER)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30106-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30106-02.html")
                .offer("30106-03.htm")
                .pages("30106-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MASTER_DUFNER).atStep(MEET_TERRY).open("30106-06.html");
        quest.talk(MASTER_DUFNER)
                .atStep(
                        FIND_THE_FIRST_ORE,
                        SHOW_THE_FIRST_ORE,
                        FIND_FOUR_ORES,
                        SHOW_FOUR_ORES,
                        MEET_VIKTOR,
                        ASK_TERRY_FOR_HIS_NAME,
                        SHOW_HAWKEYES_LETTER,
                        HUNT_MEDUSAS,
                        BRING_THE_SCALES,
                        MEET_MARINA,
                        MEET_BRUNON,
                        BRING_THE_TOOLS,
                        BRING_THE_RESULT,
                        HUNT_THE_HOSTS,
                        BRING_THE_ABYSS_ORES)
                .open("30106-07.html");
        quest.talk(MASTER_DUFNER).atStep(RETURN).run(this::reward);
    }

    private void registerTerry(QuestRegistration quest) {
        quest.talk(MASTER_TERRY).atStep(MEET_TERRY).open("30064-01.html");
        quest.link(MASTER_TERRY, "30064-02.html").atStep(MEET_TERRY).open();
        quest.link(MASTER_TERRY, "30064-03.html").atStep(MEET_TERRY).run(this::handOverDufnersLetter);
        quest.talk(MASTER_TERRY)
                .atStep(FIND_THE_FIRST_ORE, SHOW_THE_FIRST_ORE)
                .run(talk ->
                        talk.open(items.has(talk.player(), MYSTERIOUS_SPIRIT_ORE) ? "30064-05.html" : "30064-04.html"));
        quest.link(MASTER_TERRY, "30064-06.html").atStep(SHOW_THE_FIRST_ORE).run(this::showTheFirstOre);
        quest.link(MASTER_TERRY, "30064-07.html")
                .atStep(FIND_FOUR_ORES, SHOW_FOUR_ORES)
                .open();
        quest.talk(MASTER_TERRY)
                .atStep(FIND_FOUR_ORES, SHOW_FOUR_ORES)
                .run(talk -> talk.open(items.hasAll(talk.player(), SPIRIT_ORES) ? "30064-09.html" : "30064-08.html"));
        quest.link(MASTER_TERRY, "30064-10.html").atStep(SHOW_FOUR_ORES).run(this::showFourOres);
        quest.talk(MASTER_TERRY).atStep(MEET_VIKTOR).open("30064-11.html");
        quest.talk(MASTER_TERRY).atStep(ASK_TERRY_FOR_HIS_NAME).run(this::askForHisName);
        quest.talk(MASTER_TERRY).atStep(SHOW_HAWKEYES_LETTER).open("30064-13.html");
        quest.talk(MASTER_TERRY)
                .atStep(HUNT_MEDUSAS, BRING_THE_SCALES, MEET_MARINA, MEET_BRUNON, BRING_THE_TOOLS)
                .open("30064-14.html");
        quest.talk(MASTER_TERRY).atStep(BRING_THE_RESULT).open("30064-15.html");
        quest.link(MASTER_TERRY, "30064-16.html").atStep(BRING_THE_RESULT).open();
        quest.link(MASTER_TERRY, "30064-18.html").atStep(BRING_THE_RESULT).run(this::askForTheHosts);
        quest.link(MASTER_TERRY, "30064-19.html")
                .atStep(HUNT_THE_HOSTS, BRING_THE_ABYSS_ORES)
                .open();
        quest.talk(MASTER_TERRY).atStep(HUNT_THE_HOSTS).open("30064-22.html");
        quest.talk(MASTER_TERRY).atStep(BRING_THE_ABYSS_ORES).run(this::bringTheAbyssOres);
        quest.talk(MASTER_TERRY).atStep(RETURN).open("30064-24.html");
    }

    private void registerViktor(QuestRegistration quest) {
        quest.talk(TRADER_VIKTOR).atStep(MEET_VIKTOR).open("30684-01.html");
        quest.link(TRADER_VIKTOR, "30684-02.html", "30684-03.html", "30684-04.html")
                .atStep(MEET_VIKTOR)
                .open();
        quest.link(TRADER_VIKTOR, "30684-05.html").atStep(MEET_VIKTOR).run(this::giveAWrongName);
        quest.talk(TRADER_VIKTOR).atStep(ASK_TERRY_FOR_HIS_NAME).open("30684-05.html");
        quest.talk(TRADER_VIKTOR).atStep(SHOW_HAWKEYES_LETTER).open("30684-12.html");
        quest.link(TRADER_VIKTOR, "30684-06.html", "30684-07.html", "30684-08.html", "30684-09.html", "30684-10.html")
                .atStep(MEET_VIKTOR, SHOW_HAWKEYES_LETTER)
                .open();
        quest.link(TRADER_VIKTOR, "30684-11.html")
                .atStep(MEET_VIKTOR, SHOW_HAWKEYES_LETTER)
                .run(this::promiseAFavor);
        quest.talk(TRADER_VIKTOR)
                .atStep(HUNT_MEDUSAS, BRING_THE_SCALES)
                .run(talk -> talk.open(
                        items.count(talk.player(), MEDUSA_SCALES) < SCALES ? "30684-13.html" : "30684-14.html"));
        quest.link(TRADER_VIKTOR, "30684-15.html").atStep(BRING_THE_SCALES).run(this::bringTheScales);
        quest.talk(TRADER_VIKTOR).atStep(MEET_MARINA).open("30684-16.html");
        quest.talk(TRADER_VIKTOR)
                .atStep(MEET_BRUNON, BRING_THE_TOOLS, BRING_THE_RESULT)
                .open("30684-17.html");
    }

    /** A trophy the player has destroyed can be hunted for again, so each hunt goes on until the trophies are handed over. */
    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(NEER_GHOUL_BERSERKER)
                .atStep(FIND_THE_FIRST_ORE, SHOW_THE_FIRST_ORE)
                .byKiller()
                .run(this::collectTheFirstOre);
        quest.kill(MEDUSA).atStep(HUNT_MEDUSAS, BRING_THE_SCALES).byKiller().run(this::collectAScale);

        huntForFourOres(quest, OL_MAHUM_CAPTAIN, OL_MAHUM_SPIRIT_ORE);
        huntForFourOres(quest, TUREK_ORC_WARLORD, TUREK_SPIRIT_ORE);
        huntForFourOres(quest, ANT_CAPTAIN, ANT_SPIRIT_ORE);
        huntForFourOres(quest, TURAK_BUGBEAR_WARRIOR, TURAK_BUGBEAR_SPIRIT_ORE);

        huntTheHost(quest, MARSH_STAKATO_DRONE, ABYSS_SPIRIT_ORE1);
        huntTheHost(quest, BREKA_ORC_OVERLORD, ABYSS_SPIRIT_ORE2);
        huntTheHost(quest, ANT_WARRIOR_CAPTAIN, ABYSS_SPIRIT_ORE3);
        huntTheHost(quest, LETO_LIZARDMAN_WARRIOR, ABYSS_SPIRIT_ORE4);
    }

    private void huntForFourOres(QuestRegistration quest, int monster, int ore) {
        quest.kill(monster).atStep(FIND_FOUR_ORES, SHOW_FOUR_ORES).byKiller().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), ore, 1, 1) && items.hasAll(kill.player(), SPIRIT_ORES)) {
                kill.progress().advanceQuietlyTo(SHOW_FOUR_ORES);
            }
        });
    }

    private void huntTheHost(QuestRegistration quest, int monster, int ore) {
        quest.kill(monster)
                .atStep(HUNT_THE_HOSTS, BRING_THE_ABYSS_ORES)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), ore, 1, 1)
                            && items.hasAll(kill.player(), ABYSS_SPIRIT_ORES)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_ABYSS_ORES);
                    }
                });
    }

    private void collectTheFirstOre(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MYSTERIOUS_SPIRIT_ORE, 1, 1, CHANCE_OF_THE_FIRST_ORE)) {
            kill.progress().advanceQuietlyTo(SHOW_THE_FIRST_ORE);
        }
    }

    private void collectAScale(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MEDUSA_SCALES, 1, SCALES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SCALES);
        }
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, DUFNERS_LETTER, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 128);
            click.open("30106-05a.htm");
        } else {
            click.open("30106-05.htm");
        }
    }

    private void handOverDufnersLetter(QuestClick click) {
        if (items.take(click.player(), DUFNERS_LETTER, 1)) {
            items.give(click.player(), TERRYS_1ST_ORDER, 1);
            click.progress().advanceTo(FIND_THE_FIRST_ORE);
            click.open("30064-03.html");
        }
    }

    private void showTheFirstOre(QuestClick click) {
        if (takeOneOfEach(click.player(), TERRYS_1ST_ORDER, MYSTERIOUS_SPIRIT_ORE)) {
            items.give(click.player(), TERRYS_2ND_ORDER, 1);
            click.progress().advanceTo(FIND_FOUR_ORES);
            click.open("30064-06.html");
        }
    }

    private void showFourOres(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, TERRYS_2ND_ORDER) && takeOneOfEach(player, SPIRIT_ORES)) {
            items.takeAll(player, TERRYS_2ND_ORDER);
            items.give(player, TERRYS_LETTER, 1);
            items.give(player, TERRY_BOX, 1);
            click.progress().advanceTo(MEET_VIKTOR);
            click.open("30064-10.html");
        }
    }

    private void giveAWrongName(QuestClick click) {
        if (items.take(click.player(), TERRYS_LETTER, 1)) {
            items.give(click.player(), VIKTORS_LETTER, 1);
            click.progress().advanceTo(ASK_TERRY_FOR_HIS_NAME);
            click.open("30684-05.html");
        }
    }

    private void askForHisName(QuestTalk talk) {
        if (!items.take(talk.player(), VIKTORS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), HAWKEYES_LETTER, 1);
        talk.progress().advanceTo(SHOW_HAWKEYES_LETTER);
        talk.open("30064-12.html");
    }

    private void promiseAFavor(QuestClick click) {
        final Player player = click.player();
        if (items.take(player, TERRYS_LETTER, 1) || items.take(player, HAWKEYES_LETTER, 1)) {
            items.takeAll(player, TERRY_BOX);
            items.give(player, VIKTORS_REQUEST, 1);
            click.progress().advanceTo(HUNT_MEDUSAS);
            click.open("30684-11.html");
        }
    }

    private void bringTheScales(QuestClick click) {
        final Player player = click.player();
        if ((items.count(player, MEDUSA_SCALES) >= SCALES) && items.take(player, VIKTORS_REQUEST, 1)) {
            items.takeAll(player, MEDUSA_SCALES);
            items.give(player, SHILENS_SPIRIT_ORE, 1);
            items.give(player, ANALYSIS_REQUEST, 1);
            click.progress().advanceTo(MEET_MARINA);
            click.open("30684-15.html");
        }
    }

    private void askForTheAnalysis(QuestClick click) {
        if (takeOneOfEach(click.player(), SHILENS_SPIRIT_ORE, ANALYSIS_REQUEST)) {
            items.give(click.player(), MARINAS_LETTER, 1);
            click.progress().advanceTo(MEET_BRUNON);
            click.open("30715-02.html");
        }
    }

    private void fetchTheTools(QuestTalk talk) {
        if (!items.take(talk.player(), MARINAS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), EXPERIMENT_TOOLS, 1);
        talk.progress().advanceTo(BRING_THE_TOOLS);
        talk.open("30526-01.html");
    }

    private void bringTheTools(QuestClick click) {
        if (items.take(click.player(), EXPERIMENT_TOOLS, 1)) {
            items.give(click.player(), ANALYSIS_RESULT, 1);
            click.progress().advanceTo(BRING_THE_RESULT);
            click.open("30715-05.html");
        }
    }

    private void askForTheHosts(QuestClick click) {
        if (items.take(click.player(), ANALYSIS_RESULT, 1)) {
            items.give(click.player(), LIST_OF_HOST, 1);
            click.progress().advanceTo(HUNT_THE_HOSTS);
            click.open("30064-18.html");
        }
    }

    private void bringTheAbyssOres(QuestTalk talk) {
        final Player player = talk.player();
        if (!takeOneOfEach(player, ABYSS_SPIRIT_ORES)) {
            talk.open("30064-22.html");
            return;
        }

        items.takeAll(player, LIST_OF_HOST);
        items.give(player, TERRYS_REPORT, 1);
        talk.progress().advanceTo(RETURN);
        talk.open("30064-23.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TERRYS_REPORT)) {
            talk.open("30106-07.html");
            return;
        }

        items.rewardAdena(player, 187_606);
        items.give(player, MARK_OF_SEEKER, 1);
        quests.rewardExperience(player, 1_029_478, 66_768);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30106-08.html");
    }

    /** @return {@code false} when one is missing; nothing is taken then */
    private boolean takeOneOfEach(Player player, int... itemIds) {
        final List<ItemHolder> price =
                Arrays.stream(itemIds).mapToObj(itemId -> Items.item(itemId, 1)).toList();
        return items.take(player, price);
    }
}
