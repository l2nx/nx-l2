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
package app.l2nx.highfive.scripts.quests.Q00384_WarehouseKeepersPastime;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Bingo;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;

/**
 * Warehouse Keeper's Pastime (384)
 * @author Zealar
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00384_WarehouseKeepersPastime implements Script {
    private static final int QUEST_ID = 384;

    // NPCs
    private static final int CLIFF = 30182;
    private static final int WAREHOUSE_CHIEF_BAXT = 30685;

    // Items
    /** Anybody may trade it. */
    private static final int WAREHOUSE_KEEPERS_MEDAL = 5964;

    private static final int SMALL_STAKE = 10;
    private static final int LARGE_STAKE = 100;

    // Monsters
    /** With the chance of a medal. */
    private static final Map<Integer, Double> MONSTERS = Map.ofEntries(
            Map.entry(20241, 0.328), // Hunter Gargoyle
            Map.entry(20242, 0.35), // Dustwind Gargoyle
            Map.entry(20243, 0.312), // Thunder Wyrm
            Map.entry(20281, 0.35), // Dustwind Gargoyle
            Map.entry(20282, 0.312), // Thunder Wyrm
            Map.entry(20286, 0.328), // Hunter Gargoyle
            Map.entry(20556, 0.176), // Giant Monstereye
            Map.entry(20559, 0.226), // Rotting Golem
            Map.entry(20605, 0.218), // Weird Drake
            Map.entry(20635, 0.216), // Carinkain
            Map.entry(20668, 0.312), // Grave Guard
            Map.entry(20677, 0.522), // Tulben
            Map.entry(20758, 0.38), // Dragon Bearer Chief
            Map.entry(20759, 0.39), // Dragon Bearer Warrior
            Map.entry(20760, 0.372), // Dragon Bearer Archer
            Map.entry(20773, 0.802), // Conjurer Bat Lord
            Map.entry(20774, 0.844), // Conjurer Bat
            Map.entry(20942, 0.118), // Nightmare Guide
            Map.entry(20943, 0.17), // Nightmare Keeper
            Map.entry(20944, 0.144), // Nightmare Lord
            Map.entry(20945, 0.162), // Cadeine
            Map.entry(20946, 0.25), // Sanhidro
            Map.entry(20947, 0.272), // Connabi
            Map.entry(20948, 0.27), // Bartal
            Map.entry(20949, 0.32), // Luminun
            Map.entry(20950, 0.346)); // Innersen

    // Rewards by the stake: a draw below 100 gives the items of the first bound above it
    private static final Map<Integer, NavigableMap<Integer, List<Integer>>> PRIZES_FOR_THREE_LINES = Map.of(
            SMALL_STAKE,
            new TreeMap<>(Map.of(
                    16, List.of(1888), // Synthetic Cokes
                    32, List.of(1887), // Varnish of Purity
                    50, List.of(1894), // Crafted Leather
                    80, List.of(952), // Scroll: Enchant Armor (C-Grade)
                    89, List.of(1890), // Mithril Alloy
                    98, List.of(1893), // Oriharukon
                    100, List.of(951))), // Scroll: Enchant Weapon (C-Grade)
            LARGE_STAKE,
            new TreeMap<>(Map.of(
                    50, List.of(883), // Aquastone Ring
                    80, List.of(951), // Scroll: Enchant Weapon (C-Grade)
                    98, List.of(852), // Moonstone Earring
                    100, List.of(401)))); // Drake Leather Armor
    private static final Map<Integer, NavigableMap<Integer, List<Integer>>> PRIZES_FOR_NO_LINE = Map.of(
            SMALL_STAKE,
            new TreeMap<>(Map.of(
                    50, List.of(4041), // Mold Hardener
                    80, List.of(952), // Scroll: Enchant Armor (C-Grade)
                    98, List.of(1892), // Blacksmith's Frame
                    100, List.of(917))), // Necklace of Mermaid
            LARGE_STAKE,
            new TreeMap<>(Map.of(
                    50, List.of(951), // Scroll: Enchant Weapon (C-Grade)
                    80, List.of(500), // Great Helmet
                    98, List.of(2437, 2463), // Drake Leather Boots, Divine Gloves
                    100, List.of(135)))); // Samurai Longsword

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int NO_LIMIT = 0;
    private static final int RECOVER_THE_MEDALS = 1;

    /** Paid for the last game, whichever of the two keepers it was begun with. */
    private static final QuestCounter STAKE = QuestCounter.named("stake");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID).items(WAREHOUSE_KEEPERS_MEDAL);

        quest.start(CLIFF)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30182-04.html")
                .offer("30182-01.htm")
                .link("4", _ -> "30182-02.htm")
                .link("5", _ -> "30182-03.htm")
                .accept("QUEST_ACCEPTED", this::begin);
        playWith(CLIFF, "30182-09a.htm", quest);
        playWith(WAREHOUSE_CHIEF_BAXT, "30685-09a.html", quest);

        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(RECOVER_THE_MEDALS)
                .byRandomMember()
                .run(kill ->
                        items.collect(kill.player(), kill.npc(), WAREHOUSE_KEEPERS_MEDAL, 1, NO_LIMIT, chance)));
    }

    /** The player may go on with an open game at either keeper. */
    private void playWith(int keeper, String rulesPage, QuestRegistration quest) {
        final Bingo bingo = new Bingo(keeper, progress -> firstPage(keeper, progress), this::givePrize);

        quest.talk(keeper).atStep(RECOVER_THE_MEDALS).run(talk -> meet(talk, keeper, bingo));
        quest.link(keeper, "3").atStep(RECOVER_THE_MEDALS).run(click -> click.open(rulesPage));
        quest.link(keeper, "9").atStep(RECOVER_THE_MEDALS).run(click -> click.open(keeper + "-09.html"));
        quest.link(keeper, keeper + "-07.html").atStep(RECOVER_THE_MEDALS).open();
        quest.link(keeper, "7").atStep(RECOVER_THE_MEDALS).run(click -> bet(click, SMALL_STAKE, keeper, bingo));
        quest.link(keeper, "8").atStep(RECOVER_THE_MEDALS).run(click -> bet(click, LARGE_STAKE, keeper, bingo));
        quest.link(keeper, "6").atStep(RECOVER_THE_MEDALS).run(click -> {
            click.progress().drop();
            click.open(keeper + "-08.html");
        });
        bingo.register(quest, RECOVER_THE_MEDALS);
    }

    private static String firstPage(int keeper, QuestProgress progress) {
        return keeper + (progress.get(STAKE) == SMALL_STAKE ? "-10.html" : "-12.html");
    }

    private void begin(QuestClick click) {
        // The question mark at the edge of the screen.
        click.player().tell(new TutorialMarkShown(QUEST_ID));
        quests.playMilestone(click.player());
        click.open("30182-05.htm");
    }

    private void meet(QuestTalk talk, int keeper, Bingo bingo) {
        if (bingo.isOpen(talk.progress())) {
            bingo.show(talk);
        } else {
            final boolean canBet = items.count(talk.player(), WAREHOUSE_KEEPERS_MEDAL) >= SMALL_STAKE;
            talk.open(keeper + (canBet ? "-07.html" : "-06.html"));
        }
    }

    private void bet(QuestClick click, int stake, int keeper, Bingo bingo) {
        if (bingo.isOpen(click.progress())) {
            bingo.show(click);
        } else if (items.take(click.player(), WAREHOUSE_KEEPERS_MEDAL, stake)) {
            click.progress().set(STAKE, stake);
            bingo.begin(click);
        } else {
            click.open(keeper + "-11.html");
        }
    }

    private void givePrize(QuestClick click, int lines) {
        final NavigableMap<Integer, List<Integer>> prizes =
                (lines == 0 ? PRIZES_FOR_NO_LINE : PRIZES_FOR_THREE_LINES).get(click.progress().get(STAKE));
        final int draw = ClockBridge.random().nextInt(prizes.lastKey());
        for (int prize : prizes.higherEntry(draw).getValue()) {
            items.give(click.player(), prize, 1);
        }
    }
}
