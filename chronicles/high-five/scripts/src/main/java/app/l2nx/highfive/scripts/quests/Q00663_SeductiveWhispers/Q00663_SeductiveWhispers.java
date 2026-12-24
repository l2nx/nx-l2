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
package app.l2nx.highfive.scripts.quests.Q00663_SeductiveWhispers;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.Singular;

/**
 * Seductive Whispers (663)
 * @author Zoey76
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00663_SeductiveWhispers implements Script {
    // NPC
    private static final int WILBERT = 30846;

    // Items
    private static final int SPIRIT_BEAD = 8766;
    private static final int ENCHANT_WEAPON_A = 729;
    private static final int ENCHANT_ARMOR_A = 730;
    private static final int ENCHANT_WEAPON_B = 947;
    private static final int ENCHANT_ARMOR_B = 948;
    private static final int ENCHANT_WEAPON_C = 951;
    private static final int ENCHANT_WEAPON_D = 955;

    private static final List<ItemHolder> RECIPES = List.of(
            Items.item(4963, 1), // Great Sword
            Items.item(4964, 1), // Heavy War Axe
            Items.item(4965, 1), // Sprite's Staff
            Items.item(4966, 1), // Keshanberk
            Items.item(4967, 1), // Sword of Valhalla
            Items.item(4968, 1), // Kris
            Items.item(4969, 1), // Hell Knife
            Items.item(4970, 1), // Arthro Nail
            Items.item(4971, 1), // Dark Elven Long Bow
            Items.item(4972, 1), // Great Axe
            Items.item(5000, 1), // Sword of Damascus
            Items.item(5001, 1), // Lance
            Items.item(5002, 1), // Deadman's Glory
            Items.item(5003, 1), // Art of Battle Axe
            Items.item(5004, 1), // Staff of Evil Spirits
            Items.item(5005, 1), // Demon's Dagger
            Items.item(5006, 1), // Bellion Cestus
            Items.item(5007, 1)); // Bow of Peril

    private static final List<ItemHolder> WEAPON_PARTS = List.of(
            Items.item(4104, 12), // Great Sword Blade
            Items.item(4113, 12), // Great Axe Head
            Items.item(4112, 12), // Dark Elven Longbow Shaft
            Items.item(4108, 12), // Sword of Valhalla Blade
            Items.item(4111, 12), // Arthro Nail Blade
            Items.item(4106, 12), // Sprite's Staff Head
            Items.item(4109, 12), // Kris Edge
            Items.item(4107, 12), // Keshanberk Blade
            Items.item(4105, 12), // Heavy War Axe Head
            Items.item(4110, 12), // Hell Knife Edge
            Items.item(4114, 13), // Sword of Damascus Blade
            Items.item(4115, 13), // Lance Blade
            Items.item(4120, 13), // Bellion Cestus Edge
            Items.item(4118, 13), // Evil Spirit Head
            Items.item(4116, 13), // Deadman's Glory Stone
            Items.item(4117, 13), // Art of Battle Axe Blade
            Items.item(4119, 13), // Demon's Dagger Edge
            Items.item(4121, 13)); // Bow of Peril Shaft

    // Monsters
    private static final int SPITEFUL_SOUL_LEADER = 20974;
    /** Out of 1000. */
    private static final int CHANCE_OF_TWO_BEADS = 100;

    /** The chance of a bead, out of 1000. */
    private static final Map<Integer, Integer> MONSTERS = Map.ofEntries(
            Map.entry(20674, 807), // Doom Knight
            Map.entry(20678, 372), // Tortured Undead
            Map.entry(20954, 460), // Hungered Corpse
            Map.entry(20955, 537), // Ghostly Warrior
            Map.entry(20956, 540), // Past Knight
            Map.entry(20957, 565), // Nihil Invader
            Map.entry(20958, 425), // Death Agent
            Map.entry(20959, 682), // Dark Guard
            Map.entry(20960, 372), // Bloody Ghost
            Map.entry(20961, 547), // Bloody Knight
            Map.entry(20962, 522), // Bloody Priest
            Map.entry(20963, 498), // Bloody Lord
            Map.entry(20975, 975), // Spiteful Soul Wizard
            Map.entry(20976, 825), // Spiteful Soul Fighter
            Map.entry(20996, 385), // Spiteful Ghost of Ruins
            Map.entry(20997, 342), // Soldier of Grief
            Map.entry(20998, 377), // Cruel Punisher
            Map.entry(20999, 450), // Roving Soul
            Map.entry(21000, 395), // Soul of Ruins
            Map.entry(21001, 535), // Wretched Archer
            Map.entry(21002, 472), // Doom Scout
            Map.entry(21006, 502), // Doom Servant
            Map.entry(21007, 540), // Doom Guard
            Map.entry(21008, 692), // Doom Archer
            Map.entry(21009, 740), // Doom Trooper
            Map.entry(21010, 595)); // Doom Warrior

    // Misc
    private static final int MIN_LEVEL = 50;
    private static final int BET = 50;
    private static final int BET_OF_PRACTICE = 1;
    private static final int NO_LIMIT = 0;

    /** By the rounds won in a row. */
    private static final Map<Integer, Prize> PRIZES = Map.of(
            1,
            Prize.builder().adena(40000).build(),
            2,
            Prize.builder().adena(80000).build(),
            3,
            Prize.builder()
                    .adena(110000)
                    .scroll(Items.item(ENCHANT_WEAPON_D, 1))
                    .build(),
            4,
            Prize.builder()
                    .adena(199000)
                    .scroll(Items.item(ENCHANT_WEAPON_C, 1))
                    .build(),
            5,
            Prize.builder().adena(388000).drawnFrom(RECIPES).build(),
            6,
            Prize.builder().adena(675000).drawnFrom(WEAPON_PARTS).build(),
            7,
            Prize.builder()
                    .adena(1284000)
                    .scroll(Items.item(ENCHANT_WEAPON_B, 2))
                    .scroll(Items.item(ENCHANT_ARMOR_B, 2))
                    .build(),
            8,
            Prize.builder()
                    .adena(2384000)
                    .scroll(Items.item(ENCHANT_WEAPON_A, 1))
                    .scroll(Items.item(ENCHANT_ARMOR_A, 2))
                    .build());

    private static final int MOST_WINS = PRIZES.size();
    private static final long PRIZE_OF_PRACTICE = 800;

    private static final int COLLECT_AND_PLAY = 1;

    private static final QuestCounter PHASE = QuestCounter.named("phase");
    private static final QuestCounter WINS = QuestCounter.named("wins");
    /** The suit times ten and the number of pictures; 0 for an empty table. */
    private static final QuestCounter CARD_ON_TABLE = QuestCounter.named("cardOnTable");

    /** Kept by its place in this list. */
    private enum Phase {
        NO_GAME,
        BETWEEN_ROUNDS,
        PLAYER_DRAWS,
        WILBERT_DRAWS,
        ROUND_WON,
        PLAYER_DRAWS_IN_PRACTICE,
        WILBERT_DRAWS_IN_PRACTICE
    }

    /** @param drawnFrom one of them is given; empty for none */
    @Builder(toBuilder = true)
    private record Prize(
            long adena,
            @Singular List<ItemHolder> scrolls,
            @Singular("drawnItem") List<ItemHolder> drawnFrom) {}

    @Builder(toBuilder = true)
    private record Draw(int onTable, int drawn) {
        /** Whoever draws wins with five pictures of one suit, or when one of two different suits shows five. */
        boolean wins() {
            final int before = onTable % 10;
            final int now = drawn % 10;
            return (onTable / 10) == (drawn / 10) ? (before + now) == 5 : (before == 5) || (now == 5);
        }

        Map<String, String> values(int wins) {
            return Map.of(
                    "cardOnTable", String.valueOf(onTable),
                    "cardDrawn", String.valueOf(drawn),
                    "wins", String.valueOf(wins));
        }
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 663);

        quest.start(WILBERT)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30846-02.html")
                .offer("30846-01.htm")
                .pages("30846-01a.htm")
                .accept("30846-03.htm");
        quest.talk(WILBERT).atStep(COLLECT_AND_PLAY).run(this::greet);
        quest.link(WILBERT, "30846-06.html", "30846-07.html", "30846-08.html", "30846-31.html", "30846-32.html")
                .atStep(COLLECT_AND_PLAY)
                .open();
        quest.link(WILBERT, "30846-30.html").atStep(COLLECT_AND_PLAY).run(click -> {
            click.progress().drop();
            click.open("30846-30.html");
        });

        quest.link(WILBERT, "30846-09.html").atStep(COLLECT_AND_PLAY).run(this::beginRound);
        during(
                quest,
                Phase.PLAYER_DRAWS,
                "30846-14.html",
                click -> draw(click, Phase.WILBERT_DRAWS, "30846-12.html", this::winRound));
        during(
                quest,
                Phase.WILBERT_DRAWS,
                "30846-19.html",
                click -> draw(
                        click, Phase.PLAYER_DRAWS, "30846-18.html", (lost, draw) -> lose(lost, "30846-19.html", draw)));
        during(quest, Phase.ROUND_WON, "30846-20.html", click -> {
            enter(click.progress(), Phase.BETWEEN_ROUNDS);
            click.open("30846-20.html");
        });
        during(quest, Phase.ROUND_WON, "30846-21.html", click -> {
            final int wins = click.progress().get(WINS);
            endGame(click.progress());
            pay(click.player(), PRIZES.get(wins));
            click.open("30846-21.html");
        });
        during(quest, Phase.NO_GAME, "30846-21a.html", click -> click.open("30846-21a.html"));

        during(quest, Phase.NO_GAME, "30846-22.html", this::beginPractice);
        during(
                quest,
                Phase.PLAYER_DRAWS_IN_PRACTICE,
                "30846-25.html",
                click -> draw(click, Phase.WILBERT_DRAWS_IN_PRACTICE, "30846-24.html", this::winPractice));
        during(
                quest,
                Phase.WILBERT_DRAWS_IN_PRACTICE,
                "30846-29.html",
                click -> draw(
                        click,
                        Phase.PLAYER_DRAWS_IN_PRACTICE,
                        "30846-28.html",
                        (lost, draw) -> lose(lost, "30846-29.html", draw)));

        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT_AND_PLAY)
                .byRandomMember(this::isHunting)
                .run(kill -> items.collect(kill.player(), kill.npc(), SPIRIT_BEAD, 1, NO_LIMIT, chance / 1000.0)));
        quest.kill(SPITEFUL_SOUL_LEADER)
                .atStep(COLLECT_AND_PLAY)
                .byRandomMember(this::isHunting)
                .run(this::collectFromTheLeader);
    }

    private static void during(QuestRegistration quest, Phase phase, String event, Consumer<QuestClick> handler) {
        quest.link(WILBERT, event).atStep(COLLECT_AND_PLAY).run(click -> {
            if (phaseOf(click.progress()) == phase) {
                handler.accept(click);
            } else {
                click.openNothingHere();
            }
        });
    }

    private void greet(QuestTalk talk) {
        switch (phaseOf(talk.progress())) {
            case NO_GAME -> talk.open(items.has(talk.player(), SPIRIT_BEAD) ? "30846-05.html" : "30846-04.html");
            case BETWEEN_ROUNDS -> talk.open("30846-05a.html");
            case PLAYER_DRAWS -> talk.open("30846-11.html");
            case WILBERT_DRAWS -> talk.open("30846-15.html");
            case ROUND_WON ->
                talk.open(
                        "30846-16.htm",
                        Map.of("wins", String.valueOf(talk.progress().get(WINS))));
            case PLAYER_DRAWS_IN_PRACTICE -> talk.open("30846-23.html");
            case WILBERT_DRAWS_IN_PRACTICE -> talk.open("30846-26.html");
        }
    }

    private void beginRound(QuestClick click) {
        final QuestProgress progress = click.progress();
        final Phase phase = phaseOf(progress);
        if ((phase != Phase.NO_GAME) && (phase != Phase.BETWEEN_ROUNDS)) {
            click.openNothingHere();
        } else if (progress.get(WINS) > 0) {
            enter(progress, Phase.PLAYER_DRAWS);
            click.open("30846-09a.html");
        } else if (items.take(click.player(), SPIRIT_BEAD, BET)) {
            enter(progress, Phase.PLAYER_DRAWS);
            click.open("30846-09.html");
        } else {
            click.open("30846-10.html");
        }
    }

    private void beginPractice(QuestClick click) {
        if (items.take(click.player(), SPIRIT_BEAD, BET_OF_PRACTICE)) {
            enter(click.progress(), Phase.PLAYER_DRAWS_IN_PRACTICE);
            click.open("30846-22.html");
        } else {
            click.open("30846-22a.html");
        }
    }

    /** One card for whoever's turn it is: it wins, or it stays on the table for the other. */
    private static void draw(QuestClick click, Phase next, String nextPage, BiConsumer<QuestClick, Draw> whenWon) {
        final QuestProgress progress = click.progress();
        final RandomGenerator random = ClockBridge.random();
        final int suit = random.nextInt(2) + 1;
        final int pictures = random.nextInt(5) + 1;
        final Draw draw = Draw.builder()
                .onTable(progress.get(CARD_ON_TABLE))
                .drawn((suit * 10) + pictures)
                .build();
        if (draw.wins()) {
            whenWon.accept(click, draw);
            return;
        }

        enter(progress, next);
        progress.set(CARD_ON_TABLE, draw.drawn());
        click.open(nextPage, draw.values(progress.get(WINS)));
    }

    private void winRound(QuestClick click, Draw draw) {
        final QuestProgress progress = click.progress();
        final int wins = progress.get(WINS) + 1;
        if (wins < MOST_WINS) {
            enter(progress, Phase.ROUND_WON);
            progress.set(WINS, wins);
            click.open("30846-13.html", draw.values(wins));
            return;
        }

        endGame(progress);
        enter(progress, Phase.BETWEEN_ROUNDS);
        pay(click.player(), PRIZES.get(wins));
        click.open("30846-14.html", draw.values(wins));
    }

    private void winPractice(QuestClick click, Draw draw) {
        endGame(click.progress());
        items.rewardAdena(click.player(), PRIZE_OF_PRACTICE);
        click.open("30846-25.html", draw.values(0));
    }

    private static void lose(QuestClick click, String page, Draw draw) {
        endGame(click.progress());
        click.open(page, draw.values(0));
    }

    private void pay(Player player, Prize prize) {
        items.rewardAdena(player, prize.adena());
        prize.scrolls().forEach(scroll -> items.give(player, scroll.getId(), scroll.getCount()));
        if (!prize.drawnFrom().isEmpty()) {
            final ItemHolder drawn = prize.drawnFrom()
                    .get(ClockBridge.random().nextInt(prize.drawnFrom().size()));
            items.give(player, drawn.getId(), drawn.getCount());
        }
    }

    private static Phase phaseOf(QuestProgress progress) {
        return Phase.values()[progress.get(PHASE)];
    }

    /** Every phase begins with an empty table. */
    private static void enter(QuestProgress progress, Phase phase) {
        progress.set(PHASE, phase.ordinal());
        progress.set(CARD_ON_TABLE, 0);
    }

    private static void endGame(QuestProgress progress) {
        enter(progress, Phase.NO_GAME);
        progress.set(WINS, 0);
    }

    /** No beads while a game is open. */
    private boolean isHunting(Player player) {
        final QuestProgress progress = quests.of(player, getClass());
        final Phase phase = phaseOf(progress);
        return (phase == Phase.NO_GAME) || ((phase == Phase.BETWEEN_ROUNDS) && (progress.get(WINS) == 0));
    }

    private void collectFromTheLeader(QuestKill kill) {
        final int beads = ClockBridge.random().nextInt(1000) < CHANCE_OF_TWO_BEADS ? 2 : 1;
        items.collect(kill.player(), kill.npc(), SPIRIT_BEAD, beads, NO_LIMIT);
    }
}
