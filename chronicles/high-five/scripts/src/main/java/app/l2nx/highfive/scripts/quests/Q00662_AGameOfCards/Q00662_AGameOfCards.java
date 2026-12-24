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
package app.l2nx.highfive.scripts.quests.Q00662_AGameOfCards;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * A Game of Cards (662)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00662_AGameOfCards implements Script {
    // NPC
    private static final int KLUMP = 30845;

    // Items
    private static final int RED_GEM = 8765;
    private static final int ZIGGOS_GEMSTONE = 8868;
    private static final int ENCHANT_WEAPON_S = 959;
    private static final int ENCHANT_WEAPON_A = 729;
    private static final int ENCHANT_WEAPON_B = 947;
    private static final int ENCHANT_WEAPON_C = 951;
    private static final int ENCHANT_WEAPON_D = 955;
    private static final int ENCHANT_ARMOR_D = 956;

    // Misc
    private static final int MIN_LEVEL = 61;
    private static final int BET = 50;
    private static final int NO_LIMIT = 0;

    /** The chance of a gem, out of 1000. */
    private static final Map<Integer, Integer> MONSTERS = Map.ofEntries(
            Map.entry(20672, 357), // Trives
            Map.entry(20673, 357), // Falibati
            Map.entry(20674, 583), // Doom Knight
            Map.entry(20677, 435), // Tulben
            Map.entry(20955, 358), // Ghostly Warrior
            Map.entry(20958, 283), // Death Agent
            Map.entry(20959, 455), // Dark Guard
            Map.entry(20961, 365), // Bloody Knight
            Map.entry(20962, 348), // Bloody Priest
            Map.entry(20965, 457), // Chimera Piece
            Map.entry(20966, 493), // Changed Creation
            Map.entry(20968, 418), // Nonexistent Man
            Map.entry(20972, 350), // Shaman of Ancient Times
            Map.entry(20973, 453), // Forgotten Ancient People
            Map.entry(21002, 315), // Doom Scout
            Map.entry(21004, 320), // Dismal Pole
            Map.entry(21006, 335), // Doom Servant
            Map.entry(21008, 462), // Doom Archer
            Map.entry(21010, 397), // Doom Warrior
            Map.entry(21109, 507), // Hames Orc Scout
            Map.entry(21112, 552), // Hames Orc Footman
            Map.entry(21114, 587), // Cursed Guardian
            Map.entry(21116, 812), // Hames Orc Overlord
            Map.entry(21278, 483), // Antelope
            Map.entry(21279, 483), // Antelope
            Map.entry(21280, 483), // Antelope
            Map.entry(21286, 515), // Buffalo
            Map.entry(21287, 515), // Buffalo
            Map.entry(21288, 515), // Buffalo
            Map.entry(21508, 493), // Splinter Stakato
            Map.entry(21510, 527), // Splinter Stakato Soldier
            Map.entry(21513, 562), // Needle Stakato
            Map.entry(21515, 598), // Needle Stakato Soldier
            Map.entry(21520, 458), // Eye of Splendor
            Map.entry(21526, 552), // Wisdom of Splendor
            Map.entry(21530, 488), // Victory of Splendor
            Map.entry(21535, 573), // Signet of Splendor
            Map.entry(18001, 232)); // Blood Queen

    private static final int PLAY_CARDS = 1;

    /** The characters of a suit, the first one is card 1. */
    private static final String CHARACTERS = "!=TVOPSEHARDIN";

    private static final int SUITS = 5;
    private static final String FACE_UP = "FF6F6F";
    private static final String FACE_DOWN = "FFFF00";

    /** 0 while no round is open. */
    private static final List<QuestCounter> CARDS = Stream.of("card1", "card2", "card3", "card4", "card5")
            .map(QuestCounter::named)
            .toList();
    /** One bit for each card that lies face up. */
    private static final QuestCounter TURNED = QuestCounter.named("turned");

    private static final int ALL_TURNED = (1 << CARDS.size()) - 1;

    /** By the number of pairs among the five cards that show the same character: three of a kind are three pairs. */
    private static final Map<Integer, Hand> HANDS = Map.of(
            10, // five of a kind
            Hand.builder()
                    .page("30845-13.html")
                    .prizes(List.of(
                            Items.item(ZIGGOS_GEMSTONE, 43),
                            Items.item(ENCHANT_WEAPON_S, 3),
                            Items.item(ENCHANT_WEAPON_A, 1)))
                    .build(),
            6, // four of a kind
            Hand.builder()
                    .page("30845-14.html")
                    .prizes(List.of(Items.item(ENCHANT_WEAPON_S, 2), Items.item(ENCHANT_WEAPON_C, 2)))
                    .build(),
            4, // full house
            Hand.builder()
                    .page("30845-15.html")
                    .prizes(List.of(
                            Items.item(ENCHANT_WEAPON_A, 1),
                            Items.item(ENCHANT_WEAPON_B, 2),
                            Items.item(ENCHANT_WEAPON_D, 1)))
                    .build(),
            3, // three of a kind
            Hand.builder()
                    .page("30845-16.html")
                    .prizes(List.of(Items.item(ENCHANT_WEAPON_C, 2)))
                    .build(),
            2, // two pairs
            Hand.builder()
                    .page("30845-17.html")
                    .prizes(List.of(Items.item(ENCHANT_WEAPON_C, 1)))
                    .build(),
            1, // one pair
            Hand.builder()
                    .page("30845-18.html")
                    .prizes(List.of(Items.item(ENCHANT_ARMOR_D, 2)))
                    .build(),
            0, // no pair
            Hand.builder().page("30845-19.html").prizes(List.of()).build());

    @Builder(toBuilder = true)
    private record Hand(String page, List<ItemHolder> prizes) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 662);

        quest.start(KLUMP)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30845-02.html")
                .offer("30845-01.htm")
                .accept("30845-03.htm");
        quest.talk(KLUMP).atStep(PLAY_CARDS).run(this::greet);
        quest.link(
                        KLUMP,
                        "30845-06.html",
                        "30845-08.html",
                        "30845-09.html",
                        "30845-09a.html",
                        "30845-09b.html",
                        "30845-10.html")
                .atStep(PLAY_CARDS)
                .open();
        quest.link(KLUMP, "30845-07.html").atStep(PLAY_CARDS).run(click -> {
            click.progress().finishRepeatable();
            click.open("30845-07.html");
        });
        quest.link(KLUMP, "return")
                .atStep(PLAY_CARDS)
                .run(click -> openTableOr(click, hasBet(click.player()) ? "30845-05.html" : "30845-04.html"));
        quest.link(KLUMP, "playagain")
                .atStep(PLAY_CARDS)
                .run(click -> openTableOr(click, hasBet(click.player()) ? "30845-20.html" : "30845-21.html"));
        quest.link(KLUMP, "30845-11.html").atStep(PLAY_CARDS).run(this::deal);
        for (int card = 0; card < CARDS.size(); card++) {
            final int turned = card;
            quest.link(KLUMP, "turncard" + (card + 1)).atStep(PLAY_CARDS).run(click -> turn(click, turned));
        }

        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(PLAY_CARDS)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), RED_GEM, 1, NO_LIMIT, chance / 1000.0)));
    }

    private void greet(QuestTalk talk) {
        if (isRoundOpen(talk.progress())) {
            talk.open("30845-11a.html", table(talk.progress()));
        } else {
            talk.open(hasBet(talk.player()) ? "30845-05.html" : "30845-04.html");
        }
    }

    private static void openTableOr(QuestClick click, String page) {
        if (isRoundOpen(click.progress())) {
            click.open("30845-11a.html", table(click.progress()));
        } else {
            click.open(page);
        }
    }

    private void deal(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (!isRoundOpen(progress)) {
            if (!items.take(click.player(), RED_GEM, BET)) {
                return;
            }

            final int[] drawn = ClockBridge.random()
                    .ints(0, SUITS * CHARACTERS.length())
                    .distinct()
                    .limit(CARDS.size())
                    .toArray();
            for (int card = 0; card < drawn.length; card++) {
                progress.set(CARDS.get(card), (drawn[card] % CHARACTERS.length()) + 1);
            }
            progress.set(TURNED, 0);
            click.open("30845-11.html");
        } else {
            click.open("30845-11a.html", table(progress));
        }
    }

    private void turn(QuestClick click, int card) {
        final QuestProgress progress = click.progress();
        if (!isRoundOpen(progress)) {
            return;
        }

        progress.set(TURNED, progress.get(TURNED) | (1 << card));
        final Map<String, String> table = table(progress);
        if (progress.get(TURNED) != ALL_TURNED) {
            click.open("30845-12.html", table);
            return;
        }

        final Hand hand = HANDS.get(equalPairs(progress));
        CARDS.forEach(shown -> progress.set(shown, 0));
        hand.prizes().forEach(prize -> items.reward(click.player(), prize.getId(), prize.getCount()));
        click.open(hand.page(), table);
    }

    private boolean hasBet(Player player) {
        return items.count(player, RED_GEM) >= BET;
    }

    private static boolean isRoundOpen(QuestProgress progress) {
        return progress.get(CARDS.getFirst()) > 0;
    }

    private static int equalPairs(QuestProgress progress) {
        int pairs = 0;
        for (int card = 0; card < CARDS.size(); card++) {
            for (int other = card + 1; other < CARDS.size(); other++) {
                if (progress.get(CARDS.get(card)) == progress.get(CARDS.get(other))) {
                    pairs++;
                }
            }
        }
        return pairs;
    }

    /** What the page shows of the five cards. */
    private static Map<String, String> table(QuestProgress progress) {
        final Map<String, String> values = new HashMap<>();
        for (int card = 0; card < CARDS.size(); card++) {
            final boolean turned = (progress.get(TURNED) & (1 << card)) != 0;
            final int character = progress.get(CARDS.get(card)) - 1;
            values.put("color" + (card + 1), turned ? FACE_UP : FACE_DOWN);
            values.put("card" + (card + 1), turned ? String.valueOf(CHARACTERS.charAt(character)) : "?");
        }
        return values;
    }
}
