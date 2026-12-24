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
package app.l2nx.highfive.scripts.quests.Q00219_TestimonyOfFate;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/**
 * Testimony Of Fate (219)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00219_TestimonyOfFate implements Script {
    // NPCs
    private static final int MAGISTER_ROA = 30114;
    private static final int WAREHOUSE_KEEPER_NORMAN = 30210;
    private static final int TETRARCH_THIFIELL = 30358;
    private static final int ARKENIA = 30419;
    private static final int MASTER_IXIA = 30463;
    private static final int MAGISTER_KAIRA = 30476;
    private static final int ALDERS_SPIRIT = 30613;
    private static final int BROTHER_METHEUS = 30614;
    private static final int BLOODY_PIXY = 31845;
    private static final int BLIGHT_TREANT = 31850;

    // Items
    private static final int KAIRAS_LETTER = 3173;
    private static final int METHEUSS_FUNERAL_JAR = 3174;
    private static final int KASANDRAS_REMAINS = 3175;
    private static final int HERBALISM_TEXTBOOK = 3176;
    private static final int IXIAS_LIST = 3177;
    private static final int MEDUSAS_ICHOR = 3178;
    private static final int MARSH_SPIDER_FLUIDS = 3179;
    private static final int DEAD_SEEKER_DUNG = 3180;
    private static final int TYRANTS_BLOOD = 3181;
    private static final int NIGHTSHADE_ROOT = 3182;
    private static final int BELLADONNA = 3183;
    private static final int ALDERS_SKULL1 = 3184;
    private static final int ALDERS_SKULL2 = 3185;
    private static final int ALDERS_RECEIPT = 3186;
    private static final int REVELATIONS_MANUSCRIPT = 3187;
    private static final int KAIRAS_INSTRUCTIONS = 3188;
    private static final int KAIRAS_RECOMMENDATION = 3189;
    private static final int PALUS_CHARM = 3190;
    private static final int THIFIELLS_LETTER = 3191;
    private static final int ARKENIAS_NOTE = 3192;
    private static final int PIXY_GARNET = 3193;
    private static final int GRANDISS_SKULL = 3194;
    private static final int KARUL_BUGBEAR_SKULL = 3195;
    private static final int BREKA_OVERLORD_SKULL = 3196;
    private static final int LETO_OVERLORD_SKULL = 3197;
    private static final int RED_FAIRY_DUST = 3198;
    private static final int TIMIRIRAN_SEED = 3199;
    private static final int BLACK_WILLOW_LEAF = 3200;
    private static final int BLIGHT_TREANT_SAP = 3201;
    private static final int ARKENIAS_LETTER = 3202;
    private static final int[] MATERIALS = {
        MEDUSAS_ICHOR, MARSH_SPIDER_FLUIDS, DEAD_SEEKER_DUNG, TYRANTS_BLOOD, NIGHTSHADE_ROOT
    };
    private static final int[] SKULLS = {GRANDISS_SKULL, KARUL_BUGBEAR_SKULL, BREKA_OVERLORD_SKULL, LETO_OVERLORD_SKULL
    };

    // Reward
    private static final int MARK_OF_FATE = 3172;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int HANGMAN_TREE = 20144;
    private static final int MARSH_STAKATO = 20157;
    private static final int MEDUSA = 20158;
    private static final int TYRANT = 20192;
    private static final int TYRANT_KINGPIN = 20193;
    private static final int DEAD_SEEKER = 20202;
    private static final int MARSH_STAKATO_WORKER = 20230;
    private static final int MARSH_STAKATO_SOLDIER = 20232;
    private static final int MARSH_SPIDER = 20233;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int GRANDIS = 20554;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int KARUL_BUGBEAR = 20600;

    // Quest Monster
    private static final int BLACK_WILLOW_LURKER = 27079;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int LEVEL_FOR_THE_INITIATION = 38;
    private static final int NEEDED_OF_A_MATERIAL = 10;
    private static final Location PLACE_OF_THE_SPIRIT = new Location(78977, 149036, -3597);
    private static final Duration STAY_OF_THE_SPIRIT = Duration.ofSeconds(200);

    private static final int MEET_METHEUS = 1;
    private static final int FIND_THE_REMAINS = 2;
    private static final int BRING_THE_REMAINS = 3;
    private static final int LOOK_FOR_AN_EXPERT = 4;
    private static final int MEET_IXIA = 5;
    private static final int HUNT_FOR_THE_MATERIALS = 6;
    private static final int BRING_THE_MATERIALS = 7;
    private static final int BRING_THE_BELLADONNA = 8;
    private static final int RETURN_TO_KAIRA = 9;
    private static final int MEET_THE_SPIRIT = 10;
    private static final int MEET_ROA = 11;
    private static final int GO_TO_THE_WAREHOUSE = 12;
    private static final int BRING_THE_MANUSCRIPT = 13;
    private static final int GAIN_EXPERIENCE = 14;
    private static final int MEET_THIFIELL = 15;
    private static final int MEET_ARKENIA = 16;
    private static final int MAKE_THE_INK = 17;
    private static final int RETURN_TO_THIFIELL = 18;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 219)
                .items(
                        KAIRAS_LETTER,
                        METHEUSS_FUNERAL_JAR,
                        KASANDRAS_REMAINS,
                        HERBALISM_TEXTBOOK,
                        IXIAS_LIST,
                        MEDUSAS_ICHOR,
                        MARSH_SPIDER_FLUIDS,
                        DEAD_SEEKER_DUNG,
                        TYRANTS_BLOOD,
                        NIGHTSHADE_ROOT,
                        BELLADONNA,
                        ALDERS_SKULL1,
                        ALDERS_SKULL2,
                        ALDERS_RECEIPT,
                        REVELATIONS_MANUSCRIPT,
                        KAIRAS_INSTRUCTIONS,
                        KAIRAS_RECOMMENDATION,
                        PALUS_CHARM,
                        THIFIELLS_LETTER,
                        ARKENIAS_NOTE,
                        PIXY_GARNET,
                        GRANDISS_SKULL,
                        KARUL_BUGBEAR_SKULL,
                        BREKA_OVERLORD_SKULL,
                        LETO_OVERLORD_SKULL,
                        RED_FAIRY_DUST,
                        TIMIRIRAN_SEED,
                        BLACK_WILLOW_LEAF,
                        BLIGHT_TREANT_SAP,
                        ARKENIAS_LETTER);

        registerKaira(quest);
        registerMetheus(quest);
        registerIxia(quest);
        registerTheManuscript(quest);
        registerTheInitiation(quest);
        registerTheInk(quest);
    }

    private void registerKaira(QuestRegistration quest) {
        quest.start(MAGISTER_KAIRA)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30476-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30476-02.html")
                .requires(player -> player.isInCategory(CategoryType.DELF_2ND_GROUP), "30476-01a.html")
                .offer("30476-03.htm")
                .pages("30476-04.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MAGISTER_KAIRA).atStep(MEET_METHEUS).open("30476-06.html");
        quest.giveAgain(items, MAGISTER_KAIRA, KAIRAS_LETTER, MEET_METHEUS);
        quest.talk(MAGISTER_KAIRA).atStep(FIND_THE_REMAINS, BRING_THE_REMAINS).open("30476-07.html");
        quest.talk(MAGISTER_KAIRA).atStep(LOOK_FOR_AN_EXPERT).run(talk -> sendToIxia(talk, "30476-08.html"));
        quest.talk(MAGISTER_KAIRA)
                .atStep(MEET_IXIA, HUNT_FOR_THE_MATERIALS, BRING_THE_MATERIALS)
                .open("30476-08.html");
        quest.talk(MAGISTER_KAIRA).atStep(RETURN_TO_KAIRA).run(this::callTheSpirit);
        quest.talk(MAGISTER_KAIRA).atStep(MEET_THE_SPIRIT).run(talk -> sendToRoa(talk, "30476-10.html"));
        quest.talk(MAGISTER_KAIRA).atStep(MEET_ROA, GO_TO_THE_WAREHOUSE).open("30476-10.html");
        quest.giveAgain(items, MAGISTER_KAIRA, ALDERS_SKULL2, MEET_THE_SPIRIT, MEET_ROA);
        quest.talk(MAGISTER_KAIRA).atStep(BRING_THE_MANUSCRIPT).open("30476-11.html");
        quest.link(MAGISTER_KAIRA, "30476-12.html").atStep(BRING_THE_MANUSCRIPT).run(this::bringTheManuscript);
        quest.talk(MAGISTER_KAIRA).atStep(GAIN_EXPERIENCE).run(this::askForExperience);
        quest.talk(MAGISTER_KAIRA).atStep(MEET_THIFIELL).open("30476-16.html");
        quest.giveAgain(items, MAGISTER_KAIRA, KAIRAS_RECOMMENDATION, MEET_THIFIELL);
        quest.talk(MAGISTER_KAIRA)
                .atStep(MEET_ARKENIA, MAKE_THE_INK, RETURN_TO_THIFIELL)
                .open("30476-17.html");

        quest.talk(ALDERS_SPIRIT).atStep(MEET_THE_SPIRIT).run(talk -> sendToRoa(talk, "30613-01.html"));
        quest.talk(ALDERS_SPIRIT).atStep(MEET_ROA).open("30613-01.html");
    }

    private void registerMetheus(QuestRegistration quest) {
        quest.talk(BROTHER_METHEUS).atStep(MEET_METHEUS).run(this::takeTheJar);
        quest.talk(BROTHER_METHEUS).atStep(FIND_THE_REMAINS).open("30614-02.html");
        quest.talk(BROTHER_METHEUS).atStep(BRING_THE_REMAINS).run(this::bringTheRemains);
        quest.talk(BROTHER_METHEUS).atStep(LOOK_FOR_AN_EXPERT).run(talk -> sendToIxia(talk, "30614-04.html"));
        quest.talk(BROTHER_METHEUS)
                .atStep(MEET_IXIA, HUNT_FOR_THE_MATERIALS, BRING_THE_MATERIALS)
                .open("30614-04.html");
        quest.giveAgain(items, BROTHER_METHEUS, HERBALISM_TEXTBOOK, LOOK_FOR_AN_EXPERT, MEET_IXIA);
        quest.talk(BROTHER_METHEUS).atStep(BRING_THE_BELLADONNA).run(this::bringTheBelladonna);
        quest.giveAgain(items, BROTHER_METHEUS, ALDERS_SKULL1, RETURN_TO_KAIRA);
        quest.talk(BROTHER_METHEUS)
                .atStep(
                        RETURN_TO_KAIRA,
                        MEET_THE_SPIRIT,
                        MEET_ROA,
                        GO_TO_THE_WAREHOUSE,
                        BRING_THE_MANUSCRIPT,
                        GAIN_EXPERIENCE,
                        MEET_THIFIELL)
                .open("30614-06.html");

        quest.kill(HANGMAN_TREE)
                .atStep(FIND_THE_REMAINS, BRING_THE_REMAINS)
                .byKiller()
                .run(this::findTheRemains);
    }

    private void registerIxia(QuestRegistration quest) {
        quest.talk(MASTER_IXIA).atStep(LOOK_FOR_AN_EXPERT, MEET_IXIA).run(this::askForTheBelladonna);
        quest.talk(MASTER_IXIA)
                .atStep(HUNT_FOR_THE_MATERIALS, BRING_THE_MATERIALS)
                .run(this::bringTheMaterials);
        quest.link(MASTER_IXIA, "30463-02a.html")
                .atStep(HUNT_FOR_THE_MATERIALS, BRING_THE_MATERIALS)
                .open();
        quest.talk(MASTER_IXIA).atStep(BRING_THE_BELLADONNA).open("30463-04.html");
        quest.giveAgain(items, MASTER_IXIA, BELLADONNA, BRING_THE_BELLADONNA);
        quest.talk(MASTER_IXIA)
                .atStep(
                        RETURN_TO_KAIRA,
                        MEET_THE_SPIRIT,
                        MEET_ROA,
                        GO_TO_THE_WAREHOUSE,
                        BRING_THE_MANUSCRIPT,
                        GAIN_EXPERIENCE,
                        MEET_THIFIELL)
                .open("30463-05.html");

        registerAMaterial(quest, MEDUSAS_ICHOR, MEDUSA);
        registerAMaterial(quest, MARSH_SPIDER_FLUIDS, MARSH_SPIDER);
        registerAMaterial(quest, DEAD_SEEKER_DUNG, DEAD_SEEKER);
        registerAMaterial(quest, TYRANTS_BLOOD, TYRANT, TYRANT_KINGPIN);
        registerAMaterial(
                quest,
                NIGHTSHADE_ROOT,
                MARSH_STAKATO,
                MARSH_STAKATO_WORKER,
                MARSH_STAKATO_SOLDIER,
                MARSH_STAKATO_DRONE);
    }

    private void registerAMaterial(QuestRegistration quest, int material, int... prey) {
        quest.kill(prey)
                .atStep(HUNT_FOR_THE_MATERIALS, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectAMaterial(kill, material));
    }

    private void registerTheManuscript(QuestRegistration quest) {
        quest.talk(MAGISTER_ROA).atStep(MEET_THE_SPIRIT, MEET_ROA).open("30114-01.html");
        quest.link(MAGISTER_ROA, "30114-02.html", "30114-03.html")
                .atStep(MEET_THE_SPIRIT, MEET_ROA)
                .open();
        quest.link(MAGISTER_ROA, "30114-04.html")
                .atStep(MEET_THE_SPIRIT, MEET_ROA)
                .run(this::sayTheWords);
        quest.talk(MAGISTER_ROA).atStep(GO_TO_THE_WAREHOUSE).open("30114-05.html");
        quest.giveAgain(items, MAGISTER_ROA, ALDERS_RECEIPT, GO_TO_THE_WAREHOUSE);
        quest.talk(MAGISTER_ROA)
                .atStep(BRING_THE_MANUSCRIPT, GAIN_EXPERIENCE, MEET_THIFIELL)
                .open("30114-06.html");

        quest.talk(WAREHOUSE_KEEPER_NORMAN).atStep(GO_TO_THE_WAREHOUSE).run(this::fetchTheManuscript);
        quest.talk(WAREHOUSE_KEEPER_NORMAN).atStep(BRING_THE_MANUSCRIPT).open("30210-02.html");
        quest.giveAgain(items, WAREHOUSE_KEEPER_NORMAN, REVELATIONS_MANUSCRIPT, BRING_THE_MANUSCRIPT);
    }

    private void registerTheInitiation(QuestRegistration quest) {
        quest.talk(TETRARCH_THIFIELL).atStep(MEET_THIFIELL).run(this::showTheRecommendation);
        quest.talk(TETRARCH_THIFIELL).atStep(MEET_ARKENIA).open("30358-02.html");
        quest.giveAgain(items, TETRARCH_THIFIELL, THIFIELLS_LETTER, MEET_ARKENIA);
        quest.talk(TETRARCH_THIFIELL).atStep(MAKE_THE_INK).open("30358-03.html");
        quest.talk(TETRARCH_THIFIELL).atStep(RETURN_TO_THIFIELL).run(this::reward);

        quest.talk(ARKENIA).atStep(MEET_ARKENIA).open("30419-01.html");
        quest.link(ARKENIA, "30419-02.html").atStep(MEET_ARKENIA).run(this::askForTheInk);
        quest.talk(ARKENIA)
                .atStep(MAKE_THE_INK)
                .run(talk -> talk.open(hasTheInk(talk.player()) ? "30419-04.html" : "30419-03.html"));
        quest.link(ARKENIA, "30419-05.html").atStep(MAKE_THE_INK).run(this::beInitiated);
        quest.talk(ARKENIA).atStep(RETURN_TO_THIFIELL).open("30419-06.html");
        quest.giveAgain(items, ARKENIA, ARKENIAS_LETTER, RETURN_TO_THIFIELL);
    }

    /** Both halves of the ink are found in any order; what the player holds tells how far each of them is. */
    private void registerTheInk(QuestRegistration quest) {
        quest.talk(BLOODY_PIXY).atStep(MAKE_THE_INK).run(this::bringTheSkulls);
        quest.link(BLOODY_PIXY, "31845-02.html").atStep(MAKE_THE_INK).run(this::askForTheDust);
        registerAProof(quest, GRANDIS, PIXY_GARNET, GRANDISS_SKULL);
        registerAProof(quest, KARUL_BUGBEAR, PIXY_GARNET, KARUL_BUGBEAR_SKULL);
        registerAProof(quest, BREKA_ORC_OVERLORD, PIXY_GARNET, BREKA_OVERLORD_SKULL);
        registerAProof(quest, LETO_LIZARDMAN_OVERLORD, PIXY_GARNET, LETO_OVERLORD_SKULL);

        quest.talk(BLIGHT_TREANT).atStep(MAKE_THE_INK).run(this::bringTheLeaf);
        quest.link(BLIGHT_TREANT, "31850-02.html").atStep(MAKE_THE_INK).run(this::askForTheSap);
        registerAProof(quest, BLACK_WILLOW_LURKER, TIMIRIRAN_SEED, BLACK_WILLOW_LEAF);
    }

    /** @param pledge what the player holds since they were asked for the proof */
    private void registerAProof(QuestRegistration quest, int monster, int pledge, int proof) {
        quest.kill(monster).atStep(MAKE_THE_INK).byKiller().run(kill -> {
            final Player player = kill.player();
            if (items.has(player, pledge) && !items.has(player, proof)) {
                items.give(player, proof, 1);
                quests.playMilestone(player);
            }
        });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, KAIRAS_LETTER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 98);
            click.open("30476-05a.htm");
        } else {
            click.open("30476-05.htm");
        }
    }

    private void takeTheJar(QuestTalk talk) {
        if (!items.take(talk.player(), KAIRAS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), METHEUSS_FUNERAL_JAR, 1);
        talk.progress().advanceTo(FIND_THE_REMAINS);
        talk.open("30614-01.html");
    }

    private void findTheRemains(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, KASANDRAS_REMAINS)) {
            items.takeAll(player, METHEUSS_FUNERAL_JAR);
            items.give(player, KASANDRAS_REMAINS, 1);
            kill.progress().advanceTo(BRING_THE_REMAINS);
        }
    }

    private void bringTheRemains(QuestTalk talk) {
        if (!items.take(talk.player(), KASANDRAS_REMAINS, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), HERBALISM_TEXTBOOK, 1);
        talk.progress().advanceTo(LOOK_FOR_AN_EXPERT);
        talk.open("30614-03.html");
    }

    private static void sendToIxia(QuestTalk talk, String page) {
        talk.progress().advanceTo(MEET_IXIA);
        talk.open(page);
    }

    private void askForTheBelladonna(QuestTalk talk) {
        if (!items.take(talk.player(), HERBALISM_TEXTBOOK, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), IXIAS_LIST, 1);
        talk.progress().advanceTo(HUNT_FOR_THE_MATERIALS);
        talk.open("30463-01.html");
    }

    private void collectAMaterial(QuestKill kill, int material) {
        final Player player = kill.player();
        if (items.collect(player, kill.npc(), material, 1, NEEDED_OF_A_MATERIAL) && hasTheMaterials(player)) {
            kill.progress().advanceQuietlyTo(BRING_THE_MATERIALS);
        }
    }

    private void bringTheMaterials(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasTheMaterials(player)) {
            talk.open("30463-02.html");
            return;
        }

        items.takeAll(player, IXIAS_LIST);
        items.takeAll(player, MATERIALS);
        items.give(player, BELLADONNA, 1);
        talk.progress().advanceTo(BRING_THE_BELLADONNA);
        talk.open("30463-03.html");
    }

    private boolean hasTheMaterials(Player player) {
        return Arrays.stream(MATERIALS).allMatch(material -> items.count(player, material) >= NEEDED_OF_A_MATERIAL);
    }

    private void bringTheBelladonna(QuestTalk talk) {
        if (!items.take(talk.player(), BELLADONNA, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), ALDERS_SKULL1, 1);
        talk.progress().advanceTo(RETURN_TO_KAIRA);
        talk.open("30614-05.html");
    }

    private void callTheSpirit(QuestTalk talk) {
        if (!items.take(talk.player(), ALDERS_SKULL1, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), ALDERS_SKULL2, 1);
        final Npc spirit = spawns.spawn(ALDERS_SPIRIT, PLACE_OF_THE_SPIRIT);
        timers.with(spirit).after(STAY_OF_THE_SPIRIT, () -> spawns.despawn(spirit));
        talk.progress().advanceTo(MEET_THE_SPIRIT);
        talk.open("30476-09.html");
    }

    /** The spirit and Kaira tell the same, for who comes too late to meet him. */
    private static void sendToRoa(QuestTalk talk, String page) {
        talk.progress().advanceTo(MEET_ROA);
        talk.open(page);
    }

    private void sayTheWords(QuestClick click) {
        if (!items.take(click.player(), ALDERS_SKULL2, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ALDERS_RECEIPT, 1);
        click.progress().advanceTo(GO_TO_THE_WAREHOUSE);
        click.open("30114-04.html");
    }

    private void fetchTheManuscript(QuestTalk talk) {
        if (!items.take(talk.player(), ALDERS_RECEIPT, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), REVELATIONS_MANUSCRIPT, 1);
        talk.progress().advanceTo(BRING_THE_MANUSCRIPT);
        talk.open("30210-01.html");
    }

    private void bringTheManuscript(QuestClick click) {
        if (!items.take(click.player(), REVELATIONS_MANUSCRIPT, 1)) {
            click.openNothingHere();
            return;
        }

        if (click.player().getLevel() < LEVEL_FOR_THE_INITIATION) {
            items.give(click.player(), KAIRAS_INSTRUCTIONS, 1);
            click.progress().advanceTo(GAIN_EXPERIENCE);
            click.open("30476-13.html");
            return;
        }

        items.give(click.player(), KAIRAS_RECOMMENDATION, 1);
        click.progress().advanceTo(MEET_THIFIELL);
        click.open("30476-12.html");
    }

    private void askForExperience(QuestTalk talk) {
        if (talk.player().getLevel() < LEVEL_FOR_THE_INITIATION) {
            talk.open("30476-14.html");
            return;
        }

        items.takeAll(talk.player(), KAIRAS_INSTRUCTIONS);
        items.give(talk.player(), KAIRAS_RECOMMENDATION, 1);
        talk.progress().advanceTo(MEET_THIFIELL);
        talk.open("30476-15.html");
    }

    private void showTheRecommendation(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, KAIRAS_RECOMMENDATION, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, PALUS_CHARM, 1);
        items.give(player, THIFIELLS_LETTER, 1);
        talk.progress().advanceTo(MEET_ARKENIA);
        talk.open("30358-01.html");
    }

    private void askForTheInk(QuestClick click) {
        if (!items.take(click.player(), THIFIELLS_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ARKENIAS_NOTE, 1);
        click.progress().advanceTo(MAKE_THE_INK);
        click.open("30419-02.html");
    }

    private boolean hasTheInk(Player player) {
        return items.hasAll(player, RED_FAIRY_DUST, BLIGHT_TREANT_SAP);
    }

    private void beInitiated(QuestClick click) {
        final Player player = click.player();
        if (!hasTheInk(player)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, ARKENIAS_NOTE, RED_FAIRY_DUST, BLIGHT_TREANT_SAP);
        items.give(player, ARKENIAS_LETTER, 1);
        click.progress().advanceTo(RETURN_TO_THIFIELL);
        click.open("30419-05.html");
    }

    private void askForTheDust(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, RED_FAIRY_DUST) || items.has(player, PIXY_GARNET)) {
            click.openNothingHere();
            return;
        }

        items.give(player, PIXY_GARNET, 1);
        click.open("31845-02.html");
    }

    private void bringTheSkulls(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, RED_FAIRY_DUST)) {
            talk.open("31845-05.html");
        } else if (!items.has(player, PIXY_GARNET)) {
            talk.open("31845-01.html");
        } else if (!items.hasAll(player, SKULLS)) {
            talk.open("31845-03.html");
        } else {
            items.takeAll(player, PIXY_GARNET);
            items.takeAll(player, SKULLS);
            items.give(player, RED_FAIRY_DUST, 1);
            talk.open("31845-04.html");
        }
    }

    private void askForTheSap(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, BLIGHT_TREANT_SAP) || items.has(player, TIMIRIRAN_SEED)) {
            click.openNothingHere();
            return;
        }

        items.give(player, TIMIRIRAN_SEED, 1);
        click.open("31850-02.html");
    }

    private void bringTheLeaf(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, BLIGHT_TREANT_SAP)) {
            talk.open("31850-05.html");
        } else if (!items.has(player, TIMIRIRAN_SEED)) {
            talk.open("31850-01.html");
        } else if (!items.has(player, BLACK_WILLOW_LEAF)) {
            talk.open("31850-03.html");
        } else {
            items.takeAll(player, TIMIRIRAN_SEED, BLACK_WILLOW_LEAF);
            items.give(player, BLIGHT_TREANT_SAP, 1);
            talk.open("31850-04.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, ARKENIAS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 247_708);
        items.give(player, MARK_OF_FATE, 1);
        quests.rewardExperience(player, 1_365_470, 91_124);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30358-04.html");
    }
}
