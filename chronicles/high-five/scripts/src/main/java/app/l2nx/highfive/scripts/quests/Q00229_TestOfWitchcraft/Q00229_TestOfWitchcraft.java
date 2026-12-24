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
package app.l2nx.highfive.scripts.quests.Q00229_TestOfWitchcraft;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.CalledNpcs;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Test Of Witchcraft (229)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00229_TestOfWitchcraft implements Script {
    // NPCs
    private static final int GROCER_LARA = 30063;
    private static final int TRADER_ALEXANDRIA = 30098;
    private static final int MAGISTER_IKER = 30110;
    private static final int PRIEST_VADIN = 30188;
    private static final int TRADER_NESTLE = 30314;
    private static final int SIR_KLAUS_VASPER = 30417;
    private static final int LEOPOLD = 30435;
    private static final int MAGISTER_KAIRA = 30476;
    private static final int SHADOW_ORIM = 30630;
    private static final int WARDEN_RODERIK = 30631;
    private static final int WARDEN_ENDRIGO = 30632;
    private static final int FISHER_EVERT = 30633;

    // Items
    private static final int SWORD_OF_BINDING = 3029;
    private static final int ORIMS_DIAGRAM = 3308;
    private static final int ALEXANDRIAS_BOOK = 3309;
    private static final int IKERS_LIST = 3310;
    private static final int DIRE_WYRM_FANG = 3311;
    private static final int LETO_LIZARDMAN_CHARM = 3312;
    private static final int ENCHANTED_STONE_GOLEM_HEARTSTONE = 3313;
    private static final int LARAS_MEMO = 3314;
    private static final int NESTLES_MEMO = 3315;
    private static final int LEOPOLDS_JOURNAL = 3316;
    private static final int AKLANTOTH_1ST_GEM = 3317;
    private static final int AKLANTOTH_2ND_GEM = 3318;
    private static final int AKLANTOTH_3RD_GEM = 3319;
    private static final int AKLANTOTH_4TH_GEM = 3320;
    private static final int AKLANTOTH_5TH_GEM = 3321;
    private static final int AKLANTOTH_6TH_GEM = 3322;
    private static final int BRIMSTONE_1ST = 3323;
    private static final int ORIMS_INSTRUCTIONS = 3324;
    private static final int ORIMS_1ST_LETTER = 3325;
    private static final int ORIMS_2ND_LETTER = 3326;
    private static final int SIR_VASPERS_LETTER = 3327;
    private static final int VADINS_CRUCIFIX = 3328;
    private static final int TAMLIN_ORC_AMULET = 3329;
    private static final int VADINS_SANCTIONS = 3330;
    private static final int IKERS_AMULET = 3331;
    private static final int SOULTRAP_CRYSTAL = 3332;
    private static final int PURGATORY_KEY = 3333;
    private static final int ZERUEL_BIND_CRYSTAL = 3334;
    private static final int BRIMSTONE_2ND = 3335;
    /** Those of the undead mercenaries, in the order in which they lose them. */
    private static final int[] GEMS_OF_THE_MERCENARIES = {AKLANTOTH_4TH_GEM, AKLANTOTH_5TH_GEM, AKLANTOTH_6TH_GEM};

    private static final int[] GEMS = {
        AKLANTOTH_1ST_GEM, AKLANTOTH_2ND_GEM, AKLANTOTH_3RD_GEM, AKLANTOTH_4TH_GEM, AKLANTOTH_5TH_GEM, AKLANTOTH_6TH_GEM
    };

    // Reward
    private static final int MARK_OF_WITCHCRAFT = 3307;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int DIRE_WYRM = 20557;
    private static final int ENCHANTED_STONE_GOLEM = 20565;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int LETO_LIZARDMAN_ARCHER = 20578;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int TAMLIN_ORC = 20601;
    private static final int TAMLIN_ORC_ARCHER = 20602;

    // Quest Monster
    private static final int NAMELESS_REVENANT = 27099;
    private static final int SKELETAL_MERCENARY = 27100;
    private static final int DREVANUL_PRINCE_ZERUEL = 27101;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.WIZARD, PlayerClass.KNIGHT, PlayerClass.PALUS_KNIGHT);
    private static final int MATERIALS = 20;
    private static final List<ItemHolder> MATERIALS_FOR_IKER = List.of(
            Items.item(DIRE_WYRM_FANG, MATERIALS),
            Items.item(LETO_LIZARDMAN_CHARM, MATERIALS),
            Items.item(ENCHANTED_STONE_GOLEM_HEARTSTONE, MATERIALS));
    private static final int AMULETS = 20;
    private static final double AMULET_CHANCE = 0.5;
    private static final Duration STAY_OF_ZERUEL = Duration.ofMinutes(10);

    // Locations
    private static final Location DREVANUL_PRINCE_ZERUEL_SPAWN = new Location(13395, 169807, -3708);

    private static final int MEET_ALEXANDRIA = 1;
    private static final int FIND_THE_GEMS = 2;
    private static final int BRING_THE_GEMS = 3;
    private static final int FIGHT_THE_DEMON = 4;
    private static final int RETURN_TO_ORIM = 5;
    private static final int BORROW_SWORD_AND_CRYSTAL = 6;
    private static final int LEARN_TO_SEAL = 7;
    private static final int SEARCH_FOR_ZERUEL = 8;
    private static final int DEFEAT_ZERUEL = 9;
    private static final int SEAL_THE_EVIL = 10;

    /** How far the player is on the way to the sword, one of the values below. */
    private static final QuestCounter WAY_TO_THE_SWORD = QuestCounter.named("wayToTheSword");

    private static final int ASK_VASPER = 0;
    private static final int ASK_VADIN = 1;
    private static final int PUNISH_THE_ORCS = 2;
    private static final int SHOW_THE_SANCTIONS = 3;
    private static final int SWORD_BORROWED = 4;

    /** 1 once Iker has lent it. */
    private static final QuestCounter CRYSTAL_BORROWED = QuestCounter.named("crystalBorrowed");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;

    /** Who has called a Zeruel. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** Those who have come out of Evert. */
    private final ScriptState<CalledNpcs> princes = ScriptState.of(CalledNpcs.class, CalledNpcs::new);

    private final ScriptState<Voice> voices = ScriptState.of(Voice.class, Voice::new);

    /** A monster cries out at the first blow only. */
    private static final class Voice {
        private boolean used;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 229)
                .items(
                        SWORD_OF_BINDING,
                        ORIMS_DIAGRAM,
                        ALEXANDRIAS_BOOK,
                        IKERS_LIST,
                        DIRE_WYRM_FANG,
                        LETO_LIZARDMAN_CHARM,
                        ENCHANTED_STONE_GOLEM_HEARTSTONE,
                        LARAS_MEMO,
                        NESTLES_MEMO,
                        LEOPOLDS_JOURNAL,
                        AKLANTOTH_1ST_GEM,
                        AKLANTOTH_2ND_GEM,
                        AKLANTOTH_3RD_GEM,
                        AKLANTOTH_4TH_GEM,
                        AKLANTOTH_5TH_GEM,
                        AKLANTOTH_6TH_GEM,
                        BRIMSTONE_1ST,
                        ORIMS_INSTRUCTIONS,
                        ORIMS_1ST_LETTER,
                        ORIMS_2ND_LETTER,
                        SIR_VASPERS_LETTER,
                        VADINS_CRUCIFIX,
                        TAMLIN_ORC_AMULET,
                        VADINS_SANCTIONS,
                        IKERS_AMULET,
                        SOULTRAP_CRYSTAL,
                        PURGATORY_KEY,
                        ZERUEL_BIND_CRYSTAL,
                        BRIMSTONE_2ND);

        registerOrim(quest);
        registerAlexandria(quest);
        registerIker(quest);
        registerKaira(quest);
        registerTheGemOfLara(on, quest);
        registerTheGemsOfTheMercenaries(on, quest);
        registerTheWayToTheSword(quest);
        registerZeruel(on, quest);
    }

    private void registerOrim(QuestRegistration quest) {
        quest.start(SHADOW_ORIM)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30630-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30630-02.htm")
                .offer(player -> player.getPlayerClass() == PlayerClass.WIZARD ? "30630-03.htm" : "30630-05.htm")
                .pages("30630-04.htm", "30630-06.htm", "30630-07.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(SHADOW_ORIM).atStep(MEET_ALEXANDRIA).open("30630-09.htm");
        quest.giveAgain(items, SHADOW_ORIM, ORIMS_DIAGRAM, MEET_ALEXANDRIA);
        quest.talk(SHADOW_ORIM)
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(talk -> talk.open(items.hasAll(talk.player(), GEMS) ? "30630-11.htm" : "30630-10.htm"));
        quest.link(SHADOW_ORIM, "30630-12.htm", "30630-13.htm")
                .atStep(BRING_THE_GEMS)
                .open();
        quest.link(SHADOW_ORIM, "30630-14.htm").atStep(BRING_THE_GEMS).run(this::openTheBox);
        quest.talk(SHADOW_ORIM).atStep(FIGHT_THE_DEMON, RETURN_TO_ORIM).open("30630-15.htm");
        quest.link(SHADOW_ORIM, "30630-16.htm")
                .atStep(FIGHT_THE_DEMON, RETURN_TO_ORIM)
                .run(this::promiseToSealTheDemon);
        quest.talk(SHADOW_ORIM).atStep(BORROW_SWORD_AND_CRYSTAL).open("30630-17.htm");
        quest.giveAgain(
                items,
                SHADOW_ORIM,
                ORIMS_1ST_LETTER,
                progress -> progress.get(WAY_TO_THE_SWORD) == ASK_VASPER,
                BORROW_SWORD_AND_CRYSTAL);
        quest.giveAgain(
                items,
                SHADOW_ORIM,
                ORIMS_2ND_LETTER,
                progress -> progress.get(CRYSTAL_BORROWED) == 0,
                BORROW_SWORD_AND_CRYSTAL);
        quest.talk(SHADOW_ORIM).atStep(LEARN_TO_SEAL).run(talk -> {
            talk.progress().advanceTo(SEARCH_FOR_ZERUEL);
            talk.open("30630-18.htm");
        });
        quest.talk(SHADOW_ORIM).atStep(SEARCH_FOR_ZERUEL, DEFEAT_ZERUEL).open("30630-18.htm");
        quest.talk(SHADOW_ORIM).atStep(SEAL_THE_EVIL).open("30630-19.htm");
        quest.link(SHADOW_ORIM, "30630-20.htm", "30630-21.htm")
                .atStep(SEAL_THE_EVIL)
                .open();
        quest.link(SHADOW_ORIM, "30630-22.htm").atStep(SEAL_THE_EVIL).run(this::reward);
    }

    private void registerAlexandria(QuestRegistration quest) {
        quest.talk(TRADER_ALEXANDRIA).atStep(MEET_ALEXANDRIA).open("30098-01.htm");
        quest.link(TRADER_ALEXANDRIA, "30098-02.htm").atStep(MEET_ALEXANDRIA).open();
        quest.link(TRADER_ALEXANDRIA, "30098-03.htm").atStep(MEET_ALEXANDRIA).run(this::borrowTheAccountBook);
        quest.talk(TRADER_ALEXANDRIA).atStep(FIND_THE_GEMS, BRING_THE_GEMS).open("30098-04.htm");
        quest.giveAgain(items, TRADER_ALEXANDRIA, ALEXANDRIAS_BOOK, FIND_THE_GEMS, BRING_THE_GEMS);
        atTheStepsAfterTheGems(quest, TRADER_ALEXANDRIA, "30098-05.htm");
    }

    private void registerIker(QuestRegistration quest) {
        quest.talk(MAGISTER_IKER).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(this::askIkerForTheGem);
        quest.link(MAGISTER_IKER, "30110-02.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .open();
        quest.link(MAGISTER_IKER, "30110-03.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(this::promiseToGatherMaterials);
        gatherForIker(quest, DIRE_WYRM_FANG, DIRE_WYRM);
        gatherForIker(quest, ENCHANTED_STONE_GOLEM_HEARTSTONE, ENCHANTED_STONE_GOLEM);
        gatherForIker(
                quest,
                LETO_LIZARDMAN_CHARM,
                LETO_LIZARDMAN,
                LETO_LIZARDMAN_ARCHER,
                LETO_LIZARDMAN_SOLDIER,
                LETO_LIZARDMAN_WARRIOR,
                LETO_LIZARDMAN_SHAMAN,
                LETO_LIZARDMAN_OVERLORD);

        quest.talk(MAGISTER_IKER)
                .atStep(BORROW_SWORD_AND_CRYSTAL)
                .run(talk -> talk.open(talk.progress().get(CRYSTAL_BORROWED) == 0 ? "30110-07.htm" : "30110-09.htm"));
        quest.link(MAGISTER_IKER, "30110-08.htm")
                .atStep(BORROW_SWORD_AND_CRYSTAL)
                .run(this::borrowTheCrystal);
        quest.giveAgain(
                items,
                MAGISTER_IKER,
                SOULTRAP_CRYSTAL,
                progress -> progress.get(CRYSTAL_BORROWED) == 1,
                BORROW_SWORD_AND_CRYSTAL);
        quest.talk(MAGISTER_IKER)
                .atStep(LEARN_TO_SEAL, SEARCH_FOR_ZERUEL, DEFEAT_ZERUEL)
                .open("30110-09.htm");
        quest.giveAgain(items, MAGISTER_IKER, SOULTRAP_CRYSTAL, LEARN_TO_SEAL, SEARCH_FOR_ZERUEL, DEFEAT_ZERUEL);
        quest.talk(MAGISTER_IKER).atStep(SEAL_THE_EVIL).open("30110-10.htm");
    }

    private void gatherForIker(QuestRegistration quest, int material, int... prey) {
        quest.kill(prey).atStep(FIND_THE_GEMS, BRING_THE_GEMS).byKiller().run(kill -> {
            if (items.has(kill.player(), IKERS_LIST)) {
                items.collect(kill.player(), kill.npc(), material, 1, MATERIALS);
            }
        });
    }

    private void registerKaira(QuestRegistration quest) {
        quest.talk(MAGISTER_KAIRA)
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(talk -> talk.open(items.has(talk.player(), AKLANTOTH_2ND_GEM) ? "30476-03.htm" : "30476-01.htm"));
        quest.link(MAGISTER_KAIRA, "30476-02.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(this::takeTheGemOfKaira);
        atTheStepsAfterTheGems(quest, MAGISTER_KAIRA, "30476-04.htm");
    }

    private void registerTheGemOfLara(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(GROCER_LARA).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(this::askLaraForTheGem);
        quest.link(GROCER_LARA, "30063-02.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(this::hearOfIsmael);
        atTheStepsAfterTheGems(quest, GROCER_LARA, "30063-05.htm");
        quest.talk(WARDEN_RODERIK).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(talk -> askAWarden(talk, "30631-01.htm"));
        quest.talk(WARDEN_ENDRIGO).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(talk -> askAWarden(talk, "30632-01.htm"));

        on.npc(NAMELESS_REVENANT).attack(hit -> {
            if (isLookingForGems(hit.player()) && items.has(hit.player(), LARAS_MEMO)) {
                cryOut(hit.npc(), NpcStringId.I_ABSOLUTELY_CANNOT_GIVE_IT_TO_YOU_IT_IS_MY_PRECIOUS_JEWEL);
            }
        });
        quest.kill(NAMELESS_REVENANT)
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .byKiller()
                .run(this::takeTheGemOfIsmael);
    }

    private void registerTheGemsOfTheMercenaries(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(TRADER_NESTLE).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(this::askNestleForGems);
        quest.link(TRADER_NESTLE, "30314-02.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(this::hearOfLeopold);
        quest.talk(LEOPOLD).atStep(FIND_THE_GEMS, BRING_THE_GEMS).run(this::askLeopoldForGems);
        quest.link(LEOPOLD, "30435-02.htm")
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .run(this::hearOfTheMurderers);
        atTheStepsAfterTheGems(quest, LEOPOLD, "30435-05.htm");

        on.npc(SKELETAL_MERCENARY).attack(hit -> {
            if (isLookingForGems(hit.player()) && items.has(hit.player(), LEOPOLDS_JOURNAL)) {
                cryOut(hit.npc(), NpcStringId.I_ABSOLUTELY_CANNOT_GIVE_IT_TO_YOU_IT_IS_MY_PRECIOUS_JEWEL);
            }
        });
        quest.kill(SKELETAL_MERCENARY)
                .atStep(FIND_THE_GEMS, BRING_THE_GEMS)
                .byKiller()
                .run(this::takeAGemOfTheMercenaries);
    }

    private void registerTheWayToTheSword(QuestRegistration quest) {
        quest.talk(SIR_KLAUS_VASPER).atStep(BORROW_SWORD_AND_CRYSTAL).run(this::askVasperForTheSword);
        quest.link(SIR_KLAUS_VASPER, "30417-02.htm")
                .atStep(BORROW_SWORD_AND_CRYSTAL)
                .open();
        quest.link(SIR_KLAUS_VASPER, "30417-03.htm")
                .atStep(BORROW_SWORD_AND_CRYSTAL)
                .run(this::showTheLetterToVasper);
        quest.giveAgain(
                items,
                SIR_KLAUS_VASPER,
                SIR_VASPERS_LETTER,
                progress -> progress.get(WAY_TO_THE_SWORD) == ASK_VADIN,
                BORROW_SWORD_AND_CRYSTAL);
        quest.talk(SIR_KLAUS_VASPER)
                .atStep(LEARN_TO_SEAL, SEARCH_FOR_ZERUEL, DEFEAT_ZERUEL)
                .run(this::lookAfterTheSword);
        quest.talk(SIR_KLAUS_VASPER).atStep(SEAL_THE_EVIL).open("30417-06.htm");

        quest.talk(PRIEST_VADIN).atStep(BORROW_SWORD_AND_CRYSTAL).run(this::askVadinForPermission);
        quest.giveAgain(
                items,
                PRIEST_VADIN,
                VADINS_CRUCIFIX,
                progress -> progress.get(WAY_TO_THE_SWORD) == PUNISH_THE_ORCS,
                BORROW_SWORD_AND_CRYSTAL);
        quest.giveAgain(
                items,
                PRIEST_VADIN,
                VADINS_SANCTIONS,
                progress -> progress.get(WAY_TO_THE_SWORD) == SHOW_THE_SANCTIONS,
                BORROW_SWORD_AND_CRYSTAL);
        quest.talk(PRIEST_VADIN)
                .atStep(LEARN_TO_SEAL, SEARCH_FOR_ZERUEL, DEFEAT_ZERUEL, SEAL_THE_EVIL)
                .open("30188-05.htm");
        quest.kill(TAMLIN_ORC, TAMLIN_ORC_ARCHER)
                .atStep(BORROW_SWORD_AND_CRYSTAL)
                .byKiller()
                .run(kill -> {
                    if (kill.progress().get(WAY_TO_THE_SWORD) == PUNISH_THE_ORCS) {
                        items.collect(kill.player(), kill.npc(), TAMLIN_ORC_AMULET, 1, AMULETS, AMULET_CHANCE);
                    }
                });
    }

    private void registerZeruel(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(FISHER_EVERT).atStep(LEARN_TO_SEAL, SEARCH_FOR_ZERUEL).run(this::meetEvert);
        quest.link(FISHER_EVERT, "30633-02.htm")
                .atStep(LEARN_TO_SEAL, SEARCH_FOR_ZERUEL)
                .run(this::drawTheSword);
        quest.talk(FISHER_EVERT).atStep(DEFEAT_ZERUEL).run(talk -> {
            callZeruel(talk.npc(), talk.player());
            talk.open("30633-02.htm");
        });
        quest.talk(FISHER_EVERT).atStep(SEAL_THE_EVIL).open("30633-03.htm");

        on.npc(DREVANUL_PRINCE_ZERUEL).attack(this::strikeZeruel);
        quest.kill(DREVANUL_PRINCE_ZERUEL).atStep(DEFEAT_ZERUEL).byEveryMember().run(this::sealZeruel);
    }

    private static void atTheStepsAfterTheGems(QuestRegistration quest, int npc, String page) {
        quest.talk(npc)
                .atStep(
                        FIGHT_THE_DEMON,
                        RETURN_TO_ORIM,
                        BORROW_SWORD_AND_CRYSTAL,
                        LEARN_TO_SEAL,
                        SEARCH_FOR_ZERUEL,
                        DEFEAT_ZERUEL,
                        SEAL_THE_EVIL)
                .open(page);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, ORIMS_DIAGRAM, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, player.getPlayerClass() == PlayerClass.WIZARD ? 122 : 104);
            SecondClassDiamonds.given(player);
            click.open("30630-08a.htm");
        } else {
            click.open("30630-08.htm");
        }
    }

    private void borrowTheAccountBook(QuestClick click) {
        if (!items.take(click.player(), ORIMS_DIAGRAM, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ALEXANDRIAS_BOOK, 1);
        click.progress().advanceTo(FIND_THE_GEMS);
        click.open("30098-03.htm");
    }

    /** @return whether it was the last one the player lacked */
    private boolean gainAGem(Player player, QuestProgress progress, int gem) {
        items.give(player, gem, 1);
        final boolean all = items.hasAll(player, GEMS);
        if (all) {
            progress.advanceTo(BRING_THE_GEMS);
        }
        return all;
    }

    private void askIkerForTheGem(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, AKLANTOTH_1ST_GEM)) {
            talk.open("30110-06.htm");
        } else if (!items.has(player, IKERS_LIST)) {
            talk.open("30110-01.htm");
        } else if (items.take(player, MATERIALS_FOR_IKER)) {
            items.takeAll(player, IKERS_LIST);
            gainAGem(player, talk.progress(), AKLANTOTH_1ST_GEM);
            talk.open("30110-05.htm");
        } else {
            talk.open("30110-04.htm");
        }
    }

    private void promiseToGatherMaterials(QuestClick click) {
        if (hasAny(click.player(), IKERS_LIST, AKLANTOTH_1ST_GEM)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), IKERS_LIST, 1);
        click.open("30110-03.htm");
    }

    private void takeTheGemOfKaira(QuestClick click) {
        if (items.has(click.player(), AKLANTOTH_2ND_GEM)) {
            click.openNothingHere();
            return;
        }

        gainAGem(click.player(), click.progress(), AKLANTOTH_2ND_GEM);
        click.open("30476-02.htm");
    }

    private void askLaraForTheGem(QuestTalk talk) {
        if (items.has(talk.player(), AKLANTOTH_3RD_GEM)) {
            talk.open("30063-04.htm");
        } else {
            talk.open(items.has(talk.player(), LARAS_MEMO) ? "30063-03.htm" : "30063-01.htm");
        }
    }

    private void hearOfIsmael(QuestClick click) {
        if (hasAny(click.player(), LARAS_MEMO, AKLANTOTH_3RD_GEM)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), LARAS_MEMO, 1);
        click.open("30063-02.htm");
    }

    private void askAWarden(QuestTalk talk, String page) {
        if (hasAny(talk.player(), LARAS_MEMO, AKLANTOTH_3RD_GEM)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheGemOfIsmael(QuestKill kill) {
        final Player player = kill.player();
        if (items.take(player, LARAS_MEMO, 1) && !gainAGem(player, kill.progress(), AKLANTOTH_3RD_GEM)) {
            quests.playFound(player);
        }
    }

    private void askNestleForGems(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, NESTLES_MEMO)) {
            talk.open("30314-03.htm");
        } else {
            talk.open(knowsTheMurderers(player) ? "30314-04.htm" : "30314-01.htm");
        }
    }

    private void hearOfLeopold(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, NESTLES_MEMO) || knowsTheMurderers(player)) {
            click.openNothingHere();
            return;
        }

        items.give(player, NESTLES_MEMO, 1);
        click.open("30314-02.htm");
    }

    private void askLeopoldForGems(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, NESTLES_MEMO)) {
            talk.open("30435-01.htm");
        } else if (items.hasAll(player, GEMS_OF_THE_MERCENARIES)) {
            talk.open("30435-04.htm");
        } else if (knowsTheMurderers(player)) {
            // Without the journal a lost gem could not be found again.
            if (!items.has(player, LEOPOLDS_JOURNAL)) {
                items.give(player, LEOPOLDS_JOURNAL, 1);
            }
            talk.open("30435-03.htm");
        } else {
            talk.openNothingHere();
        }
    }

    private void hearOfTheMurderers(QuestClick click) {
        if (!items.take(click.player(), NESTLES_MEMO, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), LEOPOLDS_JOURNAL, 1);
        click.open("30435-02.htm");
    }

    private boolean knowsTheMurderers(Player player) {
        return items.has(player, LEOPOLDS_JOURNAL) || hasAny(player, GEMS_OF_THE_MERCENARIES);
    }

    private void takeAGemOfTheMercenaries(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, LEOPOLDS_JOURNAL)) {
            return;
        }

        Arrays.stream(GEMS_OF_THE_MERCENARIES)
                .filter(gem -> !items.has(player, gem))
                .findFirst()
                .ifPresent(gem -> {
                    if (!gainAGem(player, kill.progress(), gem)) {
                        quests.playFound(player);
                    }
                });
        if (items.hasAll(player, GEMS_OF_THE_MERCENARIES)) {
            items.takeAll(player, LEOPOLDS_JOURNAL);
        }
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        final List<ItemHolder> gems =
                Arrays.stream(GEMS).mapToObj(gem -> Items.item(gem, 1)).toList();
        if (!items.take(player, gems)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, ALEXANDRIAS_BOOK);
        items.give(player, BRIMSTONE_1ST, 1);
        click.progress().advanceTo(FIGHT_THE_DEMON);
        final Npc zeruel = spawns.spawnNear(DREVANUL_PRINCE_ZERUEL, click.npc().getLocation());
        belongTo(player, zeruel);
        click.open("30630-14.htm");
    }

    private void promiseToSealTheDemon(QuestClick click) {
        final Player player = click.player();
        items.takeAll(player, BRIMSTONE_1ST);
        items.give(player, ORIMS_INSTRUCTIONS, 1);
        items.give(player, ORIMS_1ST_LETTER, 1);
        items.give(player, ORIMS_2ND_LETTER, 1);
        click.progress().advanceTo(BORROW_SWORD_AND_CRYSTAL);
        click.open("30630-16.htm");
    }

    private void borrowTheCrystal(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, ORIMS_2ND_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, IKERS_AMULET, 1);
        items.give(player, SOULTRAP_CRYSTAL, 1);
        click.progress().set(CRYSTAL_BORROWED, 1);
        if (click.progress().get(WAY_TO_THE_SWORD) == SWORD_BORROWED) {
            click.progress().advanceTo(LEARN_TO_SEAL);
        }
        click.open("30110-08.htm");
    }

    private void askVasperForTheSword(QuestTalk talk) {
        switch (talk.progress().get(WAY_TO_THE_SWORD)) {
            case ASK_VASPER -> talk.open("30417-01.htm");
            case ASK_VADIN, PUNISH_THE_ORCS -> talk.open("30417-04.htm");
            case SHOW_THE_SANCTIONS -> borrowTheSword(talk);
            default -> lookAfterTheSword(talk);
        }
    }

    private void showTheLetterToVasper(QuestClick click) {
        if (!items.take(click.player(), ORIMS_1ST_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), SIR_VASPERS_LETTER, 1);
        click.progress().set(WAY_TO_THE_SWORD, ASK_VADIN);
        click.open("30417-03.htm");
    }

    private void borrowTheSword(QuestTalk talk) {
        if (!items.take(talk.player(), VADINS_SANCTIONS, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), SWORD_OF_BINDING, 1);
        talk.progress().set(WAY_TO_THE_SWORD, SWORD_BORROWED);
        if (talk.progress().get(CRYSTAL_BORROWED) == 1) {
            talk.progress().advanceTo(LEARN_TO_SEAL);
        }
        talk.open("30417-05.htm");
    }

    /** No quest item in the data, so {@code giveAgain} refuses it; it can be neither sold nor traded all the same. */
    private void lookAfterTheSword(QuestTalk talk) {
        if (!items.owns(talk.player(), SWORD_OF_BINDING)) {
            items.give(talk.player(), SWORD_OF_BINDING, 1);
        }
        talk.open("30417-06.htm");
    }

    private void askVadinForPermission(QuestTalk talk) {
        switch (talk.progress().get(WAY_TO_THE_SWORD)) {
            case ASK_VADIN -> acceptTheTrial(talk);
            case PUNISH_THE_ORCS -> bringTheAmulets(talk);
            case SHOW_THE_SANCTIONS -> talk.open("30188-04.htm");
            case SWORD_BORROWED -> talk.open("30188-05.htm");
            default -> talk.openNothingHere();
        }
    }

    private void acceptTheTrial(QuestTalk talk) {
        if (!items.take(talk.player(), SIR_VASPERS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), VADINS_CRUCIFIX, 1);
        talk.progress().set(WAY_TO_THE_SWORD, PUNISH_THE_ORCS);
        talk.open("30188-01.htm");
    }

    private void bringTheAmulets(QuestTalk talk) {
        if (!items.take(talk.player(), TAMLIN_ORC_AMULET, AMULETS)) {
            talk.open("30188-02.htm");
            return;
        }

        items.takeAll(talk.player(), VADINS_CRUCIFIX);
        items.give(talk.player(), VADINS_SANCTIONS, 1);
        talk.progress().set(WAY_TO_THE_SWORD, SHOW_THE_SANCTIONS);
        talk.open("30188-03.htm");
    }

    private void meetEvert(QuestTalk talk) {
        if (hasSwordAndCrystal(talk.player())) {
            talk.open("30633-01.htm");
        } else {
            talk.openNothingHere();
        }
    }

    private void drawTheSword(QuestClick click) {
        if (!hasSwordAndCrystal(click.player())) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), BRIMSTONE_2ND, 1);
        click.progress().advanceTo(DEFEAT_ZERUEL);
        callZeruel(click.npc(), click.player());
        click.open("30633-02.htm");
    }

    private void callZeruel(Npc evert, Player player) {
        if (!princes.of(evert).isAnyThereFor(player)) {
            final Npc zeruel = spawns.spawn(DREVANUL_PRINCE_ZERUEL, DREVANUL_PRINCE_ZERUEL_SPAWN);
            princes.of(evert).add(zeruel, player);
            belongTo(player, zeruel);
        }
    }

    private void belongTo(Player player, Npc zeruel) {
        calls.of(zeruel).set(zeruel, player);
        timers.with(zeruel).after(STAY_OF_ZERUEL, () -> {
            // The kill is told a while after the death.
            if (!zeruel.isDead()) {
                spawns.despawn(zeruel);
            }
        });
    }

    private void strikeZeruel(Attack hit) {
        final Player player = hit.player();
        final Npc zeruel = hit.npc();
        final QuestProgress progress = quests.of(player, getClass());
        if (progress.isAtStep(FIGHT_THE_DEMON) && calls.of(zeruel).isCalledBy(player)) {
            speech.say(zeruel, NpcStringId.I_LL_TAKE_YOUR_LIVES_LATER);
            spawns.despawn(zeruel);
            progress.advanceTo(RETURN_TO_ORIM);
        } else if (progress.isAtStep(DEFEAT_ZERUEL)
                && (player.getActiveWeaponItem() != null)
                && (player.getActiveWeaponItem().getId() == SWORD_OF_BINDING)) {
            cryOut(zeruel, NpcStringId.THAT_SWORD_IS_REALLY);
        }
    }

    private void sealZeruel(QuestKill kill) {
        final Player player = kill.player();
        final Npc zeruel = kill.npc();
        if (!calls.of(zeruel).isCalledBy(player)
                || (zeruel.getKillingBlowWeapon() != SWORD_OF_BINDING)
                || !items.take(player, SOULTRAP_CRYSTAL, 1)) {
            return;
        }

        speech.say(zeruel, NpcStringId.NO_I_HAVEN_T_COMPLETELY_FINISHED_THE_COMMAND_FOR_DESTRUCTION_AND_SLAUGHTER_YET);
        items.takeAll(player, BRIMSTONE_2ND);
        items.give(player, PURGATORY_KEY, 1);
        items.give(player, ZERUEL_BIND_CRYSTAL, 1);
        quests.playFound(player);
        kill.progress().advanceQuietlyTo(SEAL_THE_EVIL);
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 372_154);
        items.give(player, MARK_OF_WITCHCRAFT, 1);
        quests.rewardExperience(player, 2_058_244, 141_240);
        click.progress().finish();
        quests.celebrate(player);
        click.open("30630-22.htm");
    }

    private void cryOut(Npc monster, NpcStringId line) {
        final Voice voice = voices.of(monster);
        if (!voice.used) {
            voice.used = true;
            speech.say(monster, line);
        }
    }

    private boolean isLookingForGems(Player player) {
        return quests.of(player, getClass()).isAtStep(FIND_THE_GEMS, BRING_THE_GEMS);
    }

    private boolean hasSwordAndCrystal(Player player) {
        return items.hasAll(player, SWORD_OF_BINDING, SOULTRAP_CRYSTAL);
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }
}
