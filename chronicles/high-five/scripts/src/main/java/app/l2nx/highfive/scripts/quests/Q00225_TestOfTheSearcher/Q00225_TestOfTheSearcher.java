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
package app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Searcher (225)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00225_TestOfTheSearcher implements Script {
    // NPCs
    private static final int CAPTAIN_ALEX = 30291;
    private static final int TYRA = 30420;
    private static final int TREE = 30627;
    private static final int STRONG_WOODEN_CHEST = 30628;
    private static final int MASTER_LUTHER = 30690;
    private static final int MILITIAMAN_LEIRYNN = 30728;
    private static final int DRUNKARD_BORYS = 30729;
    private static final int BODYGUARD_JAX = 30730;

    // Items
    private static final int LUTHERS_LETTER = 2784;
    private static final int ALEXS_WARRANT = 2785;
    private static final int LEIRYNNS_1ST_ORDER = 2786;
    private static final int DELU_TOTEM = 2787;
    private static final int LEIRYNNS_2ND_ORDER = 2788;
    private static final int CHIEF_KALKIS_FANG = 2789;
    private static final int LEIRYNNS_REPORT = 2790;
    private static final int STRINGE_MAP = 2791;
    private static final int LAMBERTS_MAP = 2792;
    private static final int ALEXS_LETTER = 2793;
    private static final int ALEXS_ORDER = 2794;
    private static final int WINE_CATALOG = 2795;
    private static final int TYRAS_CONTRACT = 2796;
    private static final int RED_SPORE_DUST = 2797;
    private static final int MALRUKIAN_WINE = 2798;
    private static final int OLD_ORDER = 2799;
    private static final int JAXS_DIARY = 2800;
    private static final int TORN_MAP_PIECE_1ST = 2801;
    private static final int TORN_MAP_PIECE_2ND = 2802;
    private static final int SOLTS_MAP = 2803;
    private static final int MAKELS_MAP = 2804;
    private static final int COMBINED_MAP = 2805;
    private static final int RUSTED_KEY = 2806;
    private static final int GOLD_BAR = 2807;
    private static final int ALEXS_RECOMMEND = 2808;

    // Reward
    private static final int MARK_OF_SEARCHER = 2809;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int HANGMAN_TREE = 20144;
    private static final int ROAD_SCAVENGER = 20551;
    private static final int GIANT_FUNGUS = 20555;
    private static final int DELU_LIZARDMAN_SHAMAN = 20781;

    // Quest Monster
    private static final int NEER_BODYGUARD = 27092;
    private static final int DELU_CHIEF_KALKIS = 27093;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.ROGUE, PlayerClass.ELVEN_SCOUT, PlayerClass.ASSASSIN, PlayerClass.SCAVENGER);
    private static final int TOTEMS = 10;
    private static final int POUCHES_OF_DUST = 10;
    private static final int PIECES_OF_A_MAP = 4;
    private static final int GOLD_BARS = 20;
    private static final Location PLACE_OF_THE_TREE = new Location(10133, 157155, -2383);
    private static final Duration STAY_OF_THE_BODYGUARD = Duration.ofSeconds(200);
    private static final Duration STAY_OF_THE_CHEST = Duration.ofMinutes(10);

    private static final int MEET_ALEX = 1;
    private static final int MEET_LEIRYNN = 2;
    private static final int HUNT_THE_SHAMANS = 3;
    private static final int RETURN_TO_LEIRYNN = 4;
    private static final int KILL_KALKIS = 5;
    private static final int SHOW_THE_MAP = 6;
    private static final int REPORT_TO_ALEX = 7;
    private static final int MEET_BORYS = 8;
    private static final int MEET_TYRA = 9;
    private static final int GATHER_THE_DUST = 10;
    private static final int RETURN_TO_TYRA = 11;
    private static final int BRING_THE_WINE = 12;
    private static final int MEET_JAX = 13;
    private static final int FIND_THE_TORN_MAP = 14;
    private static final int RETURN_TO_JAX = 15;
    private static final int FIND_THE_TREASURE = 16;
    private static final int OPEN_THE_CHEST = 17;
    private static final int BRING_THE_GOLD = 18;
    private static final int RETURN_TO_LUTHER = 19;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Timers timers;

    private final ScriptState<Shaman> shamans = ScriptState.of(Shaman.class, Shaman::new);
    private final ScriptState<Hole> holes = ScriptState.of(Hole.class, Hole::new);
    /** Who has dug the chest out. */
    private final ScriptState<CalledNpc> chests = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private static final class Shaman {
        private boolean guarded;
    }

    /** At the root of the tree. */
    private static final class Hole {
        private final List<CalledNpc> chests = new ArrayList<>();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 225)
                .items(
                        LUTHERS_LETTER,
                        ALEXS_WARRANT,
                        LEIRYNNS_1ST_ORDER,
                        DELU_TOTEM,
                        LEIRYNNS_2ND_ORDER,
                        CHIEF_KALKIS_FANG,
                        LEIRYNNS_REPORT,
                        STRINGE_MAP,
                        LAMBERTS_MAP,
                        ALEXS_LETTER,
                        ALEXS_ORDER,
                        WINE_CATALOG,
                        TYRAS_CONTRACT,
                        RED_SPORE_DUST,
                        MALRUKIAN_WINE,
                        OLD_ORDER,
                        JAXS_DIARY,
                        TORN_MAP_PIECE_1ST,
                        TORN_MAP_PIECE_2ND,
                        SOLTS_MAP,
                        MAKELS_MAP,
                        COMBINED_MAP,
                        RUSTED_KEY,
                        GOLD_BAR,
                        ALEXS_RECOMMEND);

        registerLuther(quest);
        registerAlex(quest);
        registerLeirynn(on, quest);
        registerTheWine(quest);
        registerJax(quest);
        registerTheTreasure(quest);
    }

    private void registerLuther(QuestRegistration quest) {
        quest.start(MASTER_LUTHER)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30690-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30690-02.html")
                .offer(player -> isScavenger(player) ? "30690-04.htm" : "30690-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MASTER_LUTHER).atStep(MEET_ALEX).open("30690-06.html");
        quest.giveAgain(items, MASTER_LUTHER, LUTHERS_LETTER, MEET_ALEX);
        quest.talk(MASTER_LUTHER)
                .atStep(
                        MEET_LEIRYNN,
                        HUNT_THE_SHAMANS,
                        RETURN_TO_LEIRYNN,
                        KILL_KALKIS,
                        SHOW_THE_MAP,
                        REPORT_TO_ALEX,
                        MEET_BORYS,
                        MEET_TYRA,
                        GATHER_THE_DUST,
                        RETURN_TO_TYRA,
                        BRING_THE_WINE,
                        MEET_JAX,
                        FIND_THE_TORN_MAP,
                        RETURN_TO_JAX,
                        FIND_THE_TREASURE,
                        OPEN_THE_CHEST,
                        BRING_THE_GOLD)
                .open("30690-07.html");
        quest.talk(MASTER_LUTHER).atStep(RETURN_TO_LUTHER).run(this::reward);
    }

    private void registerAlex(QuestRegistration quest) {
        quest.talk(CAPTAIN_ALEX).atStep(MEET_ALEX).run(this::showTheLetter);
        quest.talk(CAPTAIN_ALEX).atStep(MEET_LEIRYNN).open("30291-02.html");
        quest.link(CAPTAIN_ALEX, "30291-01t.html").atStep(MEET_LEIRYNN).open();
        quest.giveAgain(items, CAPTAIN_ALEX, ALEXS_WARRANT, MEET_LEIRYNN);
        quest.talk(CAPTAIN_ALEX)
                .atStep(HUNT_THE_SHAMANS, RETURN_TO_LEIRYNN, KILL_KALKIS, SHOW_THE_MAP)
                .open("30291-03.html");
        quest.talk(CAPTAIN_ALEX).atStep(REPORT_TO_ALEX).open("30291-04.html");
        quest.link(CAPTAIN_ALEX, "30291-05.html", "30291-06.html")
                .atStep(REPORT_TO_ALEX)
                .open();
        quest.link(CAPTAIN_ALEX, "30291-07.html").atStep(REPORT_TO_ALEX).run(this::agreeToSearchForTheGold);
        quest.talk(CAPTAIN_ALEX).atStep(MEET_BORYS).open("30291-08.html");
        quest.giveAgain(items, CAPTAIN_ALEX, ALEXS_LETTER, MEET_BORYS);
        quest.talk(CAPTAIN_ALEX)
                .atStep(MEET_JAX, FIND_THE_TORN_MAP, RETURN_TO_JAX)
                .open("30291-09.html");
        quest.talk(CAPTAIN_ALEX).atStep(FIND_THE_TREASURE, OPEN_THE_CHEST).open("30291-10.html");
        quest.talk(CAPTAIN_ALEX).atStep(BRING_THE_GOLD).run(this::bringTheGold);
        quest.talk(CAPTAIN_ALEX).atStep(RETURN_TO_LUTHER).open("30291-12.html");
        quest.giveAgain(items, CAPTAIN_ALEX, ALEXS_RECOMMEND, RETURN_TO_LUTHER);
    }

    /** Trophies the player has destroyed can be hunted for again, so each hunt goes on until they are handed over. */
    private void registerLeirynn(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(MILITIAMAN_LEIRYNN).atStep(MEET_LEIRYNN).run(this::showTheWarrant);
        quest.talk(MILITIAMAN_LEIRYNN)
                .atStep(HUNT_THE_SHAMANS, RETURN_TO_LEIRYNN)
                .run(this::bringTheTotems);
        quest.talk(MILITIAMAN_LEIRYNN).atStep(KILL_KALKIS, SHOW_THE_MAP).run(this::bringTheFang);
        quest.talk(MILITIAMAN_LEIRYNN).atStep(REPORT_TO_ALEX).open("30728-06.html");
        quest.giveAgain(items, MILITIAMAN_LEIRYNN, LEIRYNNS_REPORT, REPORT_TO_ALEX);
        quest.giveAgain(items, MILITIAMAN_LEIRYNN, STRINGE_MAP, REPORT_TO_ALEX);
        quest.talk(MILITIAMAN_LEIRYNN)
                .atStep(
                        MEET_BORYS,
                        MEET_TYRA,
                        GATHER_THE_DUST,
                        RETURN_TO_TYRA,
                        BRING_THE_WINE,
                        MEET_JAX,
                        FIND_THE_TORN_MAP,
                        RETURN_TO_JAX,
                        FIND_THE_TREASURE,
                        OPEN_THE_CHEST,
                        BRING_THE_GOLD,
                        RETURN_TO_LUTHER)
                .open("30728-07.html");

        on.npc(DELU_LIZARDMAN_SHAMAN).attack(this::callTheBodyguard);
        quest.kill(DELU_LIZARDMAN_SHAMAN)
                .atStep(HUNT_THE_SHAMANS, RETURN_TO_LEIRYNN)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), DELU_TOTEM, 1, TOTEMS)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_LEIRYNN);
                    }
                });
        quest.kill(DELU_CHIEF_KALKIS)
                .atStep(KILL_KALKIS, SHOW_THE_MAP)
                .byKiller()
                .run(this::searchKalkis);
    }

    private void registerTheWine(QuestRegistration quest) {
        quest.talk(DRUNKARD_BORYS).atStep(MEET_BORYS).run(this::askBorys);
        quest.talk(DRUNKARD_BORYS).atStep(MEET_TYRA).open("30729-02.html");
        quest.giveAgain(items, DRUNKARD_BORYS, WINE_CATALOG, MEET_TYRA);
        quest.talk(DRUNKARD_BORYS).atStep(BRING_THE_WINE).run(this::loosenTheTongueOfBorys);
        quest.talk(DRUNKARD_BORYS).atStep(MEET_JAX).open("30729-04.html");
        quest.giveAgain(items, DRUNKARD_BORYS, OLD_ORDER, MEET_JAX);
        quest.talk(DRUNKARD_BORYS)
                .atStep(
                        FIND_THE_TORN_MAP,
                        RETURN_TO_JAX,
                        FIND_THE_TREASURE,
                        OPEN_THE_CHEST,
                        BRING_THE_GOLD,
                        RETURN_TO_LUTHER)
                .open("30729-05.html");

        quest.talk(TYRA).atStep(MEET_TYRA).open("30420-01.html");
        quest.link(TYRA, "30420-01a.html").atStep(MEET_TYRA).run(this::signTheContract);
        quest.talk(TYRA).atStep(GATHER_THE_DUST, RETURN_TO_TYRA).run(this::bringTheDust);
        quest.talk(TYRA)
                .atStep(
                        BRING_THE_WINE,
                        MEET_JAX,
                        FIND_THE_TORN_MAP,
                        RETURN_TO_JAX,
                        FIND_THE_TREASURE,
                        OPEN_THE_CHEST,
                        BRING_THE_GOLD,
                        RETURN_TO_LUTHER)
                .open("30420-04.html");
        quest.giveAgain(items, TYRA, MALRUKIAN_WINE, BRING_THE_WINE);
        quest.kill(GIANT_FUNGUS)
                .atStep(GATHER_THE_DUST, RETURN_TO_TYRA)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), RED_SPORE_DUST, 1, POUCHES_OF_DUST)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_TYRA);
                    }
                });
    }

    private void registerJax(QuestRegistration quest) {
        quest.talk(BODYGUARD_JAX).atStep(MEET_JAX).open("30730-01.html");
        quest.link(BODYGUARD_JAX, "30730-01a.html", "30730-01b.html", "30730-01c.html")
                .atStep(MEET_JAX)
                .open();
        quest.link(BODYGUARD_JAX, "30730-01d.html").atStep(MEET_JAX).run(this::askForTheOtherPieces);
        quest.talk(BODYGUARD_JAX).atStep(FIND_THE_TORN_MAP, RETURN_TO_JAX).run(this::putTheMapTogether);
        quest.link(BODYGUARD_JAX, "30730-02.html", "30730-02a.html", "30730-02b.html")
                .atStep(FIND_THE_TORN_MAP, RETURN_TO_JAX)
                .open();
        quest.talk(BODYGUARD_JAX)
                .atStep(FIND_THE_TREASURE, OPEN_THE_CHEST, BRING_THE_GOLD, RETURN_TO_LUTHER)
                .open("30730-04.html");

        quest.kill(HANGMAN_TREE)
                .atStep(FIND_THE_TORN_MAP, RETURN_TO_JAX)
                .byKiller()
                .run(kill -> findAPiece(kill, TORN_MAP_PIECE_2ND, 0.5, MAKELS_MAP));
        quest.kill(ROAD_SCAVENGER)
                .atStep(FIND_THE_TORN_MAP, RETURN_TO_JAX)
                .byKiller()
                .run(kill -> findAPiece(kill, TORN_MAP_PIECE_1ST, 1, SOLTS_MAP));
    }

    private void registerTheTreasure(QuestRegistration quest) {
        quest.talk(TREE)
                .atStep(FIND_THE_TREASURE, OPEN_THE_CHEST, BRING_THE_GOLD)
                .run(talk -> {
                    if (isAnythingLeftToDig(talk.npc(), talk.player())) {
                        talk.open("30627-01.html");
                    } else {
                        talk.openNothingHere();
                    }
                });
        quest.link(TREE, "30627-01a.html")
                .atStep(FIND_THE_TREASURE, OPEN_THE_CHEST, BRING_THE_GOLD)
                .run(this::dig);
        quest.talk(STRONG_WOODEN_CHEST).atStep(OPEN_THE_CHEST).run(talk -> {
            if (chests.of(talk.npc()).isCalledBy(talk.player()) && items.has(talk.player(), RUSTED_KEY)) {
                talk.open("30628-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(STRONG_WOODEN_CHEST, "30628-01a.html").atStep(OPEN_THE_CHEST).run(this::unlockTheChest);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, LUTHERS_LETTER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, isScavenger(player) ? 82 : 96);
            SecondClassDiamonds.given(player);
            click.open("30690-05a.htm");
        } else {
            click.open("30690-05.htm");
        }
    }

    private static boolean isScavenger(Player player) {
        return player.getPlayerClass() == PlayerClass.SCAVENGER;
    }

    private void showTheLetter(QuestTalk talk) {
        if (!items.take(talk.player(), LUTHERS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), ALEXS_WARRANT, 1);
        talk.progress().advanceTo(MEET_LEIRYNN);
        talk.open("30291-01.html");
    }

    private void showTheWarrant(QuestTalk talk) {
        if (!items.take(talk.player(), ALEXS_WARRANT, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LEIRYNNS_1ST_ORDER, 1);
        talk.progress().advanceTo(HUNT_THE_SHAMANS);
        talk.open("30728-01.html");
    }

    /** The first blow of a player on the hunt calls him, once for each shaman. */
    private void callTheBodyguard(Attack hit) {
        final Shaman shaman = shamans.of(hit.npc());
        if (shaman.guarded || !quests.of(hit.player(), getClass()).isAtStep(HUNT_THE_SHAMANS, RETURN_TO_LEIRYNN)) {
            return;
        }

        shaman.guarded = true;
        final Npc bodyguard = spawns.spawnNear(NEER_BODYGUARD, hit.npc().getLocation());
        ai.attack(bodyguard, hit.player());
        timers.with(bodyguard).after(STAY_OF_THE_BODYGUARD, () -> {
            // The body stays until its own decay.
            if (!bodyguard.isDead()) {
                spawns.despawn(bodyguard);
            }
        });
    }

    private void bringTheTotems(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, DELU_TOTEM) < TOTEMS) {
            talk.open("30728-02.html");
            return;
        }

        items.takeAll(player, LEIRYNNS_1ST_ORDER, DELU_TOTEM);
        items.give(player, LEIRYNNS_2ND_ORDER, 1);
        talk.progress().advanceTo(KILL_KALKIS);
        talk.open("30728-03.html");
    }

    private void searchKalkis(QuestKill kill) {
        final Player player = kill.player();
        if (items.hasAll(player, CHIEF_KALKIS_FANG, STRINGE_MAP)) {
            return;
        }

        giveIfMissing(player, CHIEF_KALKIS_FANG);
        giveIfMissing(player, STRINGE_MAP);
        kill.progress().advanceTo(SHOW_THE_MAP);
    }

    private void giveIfMissing(Player player, int item) {
        if (!items.has(player, item)) {
            items.give(player, item, 1);
        }
    }

    private void bringTheFang(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, CHIEF_KALKIS_FANG, 1)) {
            talk.open("30728-04.html");
            return;
        }

        items.takeAll(player, LEIRYNNS_2ND_ORDER);
        items.give(player, LEIRYNNS_REPORT, 1);
        talk.progress().advanceTo(REPORT_TO_ALEX);
        talk.open("30728-05.html");
    }

    private void agreeToSearchForTheGold(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, List.of(Items.item(LEIRYNNS_REPORT, 1), Items.item(STRINGE_MAP, 1)))) {
            click.openNothingHere();
            return;
        }

        items.give(player, LAMBERTS_MAP, 1);
        items.give(player, ALEXS_LETTER, 1);
        items.give(player, ALEXS_ORDER, 1);
        click.progress().advanceTo(MEET_BORYS);
        click.open("30291-07.html");
    }

    private void askBorys(QuestTalk talk) {
        if (!items.take(talk.player(), ALEXS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), WINE_CATALOG, 1);
        talk.progress().advanceTo(MEET_TYRA);
        talk.open("30729-01.html");
    }

    private void signTheContract(QuestClick click) {
        if (!items.take(click.player(), WINE_CATALOG, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), TYRAS_CONTRACT, 1);
        click.progress().advanceTo(GATHER_THE_DUST);
        click.open("30420-01a.html");
    }

    private void bringTheDust(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, RED_SPORE_DUST) < POUCHES_OF_DUST) {
            talk.open("30420-02.html");
            return;
        }

        items.takeAll(player, TYRAS_CONTRACT, RED_SPORE_DUST);
        items.give(player, MALRUKIAN_WINE, 1);
        talk.progress().advanceTo(BRING_THE_WINE);
        talk.open("30420-03.html");
    }

    private void loosenTheTongueOfBorys(QuestTalk talk) {
        if (!items.take(talk.player(), MALRUKIAN_WINE, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), OLD_ORDER, 1);
        talk.progress().advanceTo(MEET_JAX);
        talk.open("30729-03.html");
    }

    private void askForTheOtherPieces(QuestClick click) {
        if (!items.take(click.player(), OLD_ORDER, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), JAXS_DIARY, 1);
        click.progress().advanceTo(FIND_THE_TORN_MAP);
        click.open("30730-01d.html");
    }

    private void findAPiece(QuestKill kill, int piece, double chance, int map) {
        final Player player = kill.player();
        if (items.has(player, map) || !items.collect(player, kill.npc(), piece, 1, PIECES_OF_A_MAP, chance)) {
            return;
        }

        items.takeAll(player, piece);
        items.give(player, map, 1);
        if (items.hasAll(player, SOLTS_MAP, MAKELS_MAP)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_JAX);
        }
    }

    private void putTheMapTogether(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, SOLTS_MAP, MAKELS_MAP)) {
            talk.open("30730-02.html");
            return;
        }

        items.takeAll(player, LAMBERTS_MAP, JAXS_DIARY, SOLTS_MAP, MAKELS_MAP);
        items.give(player, COMBINED_MAP, 1);
        Radar.mark(player, PLACE_OF_THE_TREE.getX(), PLACE_OF_THE_TREE.getY(), PLACE_OF_THE_TREE.getZ());
        talk.progress().advanceTo(FIND_THE_TREASURE);
        talk.open("30730-03.html");
    }

    /** Also for who has lost the key or the gold, or whose chest is gone. */
    private boolean isAnythingLeftToDig(Npc tree, Player player) {
        return (items.count(player, GOLD_BAR) < GOLD_BARS)
                && !(items.has(player, RUSTED_KEY) && isAChestThere(tree, player));
    }

    private boolean isAChestThere(Npc tree, Player player) {
        return holes.of(tree).chests.stream().anyMatch(chest -> chest.isThere() && chest.isCalledBy(player));
    }

    private void dig(QuestClick click) {
        final Player player = click.player();
        final Npc tree = click.npc();
        if (!isAnythingLeftToDig(tree, player)) {
            click.openNothingHere();
            return;
        }

        giveIfMissing(player, RUSTED_KEY);
        if (!isAChestThere(tree, player)) {
            digOutAChest(tree, player);
        }
        click.progress().advanceTo(OPEN_THE_CHEST);
        click.open("30627-01a.html");
    }

    private void digOutAChest(Npc tree, Player player) {
        final Npc chest = spawns.spawnNear(STRONG_WOODEN_CHEST, tree.getLocation());
        final CalledNpc called = chests.of(chest);
        called.set(chest, player);
        final List<CalledNpc> chestsOfTheTree = holes.of(tree).chests;
        chestsOfTheTree.removeIf(other -> !other.isThere());
        chestsOfTheTree.add(called);
        timers.with(chest).after(STAY_OF_THE_CHEST, () -> spawns.despawn(chest));
    }

    private void unlockTheChest(QuestClick click) {
        final Player player = click.player();
        if (!chests.of(click.npc()).isCalledBy(player) || !items.take(player, RUSTED_KEY, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, GOLD_BAR, GOLD_BARS - items.count(player, GOLD_BAR));
        click.progress().advanceTo(BRING_THE_GOLD);
        click.open("30628-01a.html");
        spawns.despawn(click.npc());
    }

    private void bringTheGold(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, GOLD_BAR) < GOLD_BARS) {
            talk.open("30291-10.html");
            return;
        }

        items.takeAll(player, ALEXS_ORDER, COMBINED_MAP, GOLD_BAR);
        items.give(player, ALEXS_RECOMMEND, 1);
        Radar.unmark(player, PLACE_OF_THE_TREE.getX(), PLACE_OF_THE_TREE.getY(), PLACE_OF_THE_TREE.getZ());
        talk.progress().advanceTo(RETURN_TO_LUTHER);
        talk.open("30291-11.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, ALEXS_RECOMMEND)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 161_806);
        items.give(player, MARK_OF_SEARCHER, 1);
        quests.rewardExperience(player, 894_888, 61_408);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30690-08.html");
    }
}
