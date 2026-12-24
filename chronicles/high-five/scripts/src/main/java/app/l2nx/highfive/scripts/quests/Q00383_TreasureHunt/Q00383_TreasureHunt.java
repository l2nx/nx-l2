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
package app.l2nx.highfive.scripts.quests.Q00383_TreasureHunt;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Treasure Hunt (383)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00383_TreasureHunt implements Script {
    // NPCs
    private static final int ESPEN = 30890;
    private static final int PIRATES_CHEST = 31148;

    // Items
    private static final int THIEF_KEY = 1661;
    private static final int PIRATES_TREASURE_MAP = 5915;

    // Misc
    private static final int MIN_LEVEL = 42;
    private static final int PRICE_OF_THE_MAP = 1000;

    private static final int DECIPHER_THE_MAP = 1;
    private static final int FIND_THE_CHEST = 2;

    // Rewards
    private static final List<Draw> TREASURE = List.of(
            Draw.builder()
                    .range(100)
                    .adenaOtherwise(500)
                    .prizesBelow(prizes(Map.of(
                            5, Items.item(2450, 1), // Mithril Gloves
                            6, Items.item(2451, 1), // Sage's Worn Gloves
                            18, Items.item(956, 1), // Scroll: Enchant Armor (D)
                            28, Items.item(952, 1)))) // Scroll: Enchant Armor (C)
                    .build(),
            // Greater dyes of STR, CON, DEX, INT, MEN and WIT, two of each
            Draw.builder()
                    .range(1000)
                    .adenaOtherwise(300)
                    .prizesBelow(prizes(Map.ofEntries(
                            Map.entry(25, Items.item(4481, 1)),
                            Map.entry(50, Items.item(4482, 1)),
                            Map.entry(75, Items.item(4483, 1)),
                            Map.entry(100, Items.item(4484, 1)),
                            Map.entry(125, Items.item(4485, 1)),
                            Map.entry(150, Items.item(4486, 1)),
                            Map.entry(175, Items.item(4487, 1)),
                            Map.entry(200, Items.item(4488, 1)),
                            Map.entry(225, Items.item(4489, 1)),
                            Map.entry(250, Items.item(4490, 1)),
                            Map.entry(275, Items.item(4491, 1)),
                            Map.entry(300, Items.item(4492, 1)))))
                    .build(),
            Draw.builder()
                    .range(100)
                    .adenaOtherwise(500)
                    .prizesBelow(prizes(Map.of(
                            4, Items.item(1337, 1), // Emerald
                            8, Items.item(1338, 2), // Blue Onyx
                            12, Items.item(1339, 2), // Onyx
                            16, Items.item(3447, 2), // Moonstone
                            20, Items.item(3450, 1), // Alexandrite
                            25, Items.item(3453, 1), // Fire Emerald
                            27, Items.item(3456, 1)))) // Imperial Diamond
                    .build(),
            Draw.builder()
                    .range(100)
                    .adenaOtherwise(500)
                    .prizesBelow(prizes(Map.of(
                            20, Items.item(4408, 1), // Musical Score: Theme of Love
                            40, Items.item(4409, 1), // Musical Score: Theme of Battle
                            60, Items.item(4418, 1), // Musical Score: Theme of Celebration
                            80, Items.item(4419, 1)))) // Musical Score: Theme of Comedy
                    .build());

    /** One roll: the prize of the first bound above it, adena when it is above them all. */
    @Builder(toBuilder = true)
    private record Draw(int range, long adenaOtherwise, NavigableMap<Integer, ItemHolder> prizesBelow) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 383);

        quest.start(ESPEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30890-01.html")
                .offer(player -> hasMap(player) ? "30890-03.htm" : "30890-02.html")
                .requires(click -> hasMap(click.player()), "30890-12.html")
                .pages("30890-04.htm")
                .link("30890-06.htm", player -> hasMap(player) ? "30890-06.htm" : "30890-12.html")
                .accept("30890-07.htm", this::handOverTheMap);
        on.requirePage("30890-05.htm");
        // A link of the offer that starts nothing.
        on.npc(ESPEN).link("30890-05.htm", this::sellTheMap);
        quest.talk(ESPEN).atStep(DECIPHER_THE_MAP).open("30890-13.html");
        quest.talk(ESPEN).atStep(FIND_THE_CHEST).open("30890-14.html");
        quest.link(ESPEN, "30890-08.html", "30890-09.html", "30890-10.html")
                .atStep(DECIPHER_THE_MAP)
                .open();
        quest.link(ESPEN, "30890-11.html").atStep(DECIPHER_THE_MAP).run(click -> {
            click.progress().advanceTo(FIND_THE_CHEST);
            click.open("30890-11.html");
        });

        quest.talk(PIRATES_CHEST).atStep(FIND_THE_CHEST).open("31148-01.html");
        quest.link(PIRATES_CHEST, "31148-02.html").atStep(FIND_THE_CHEST).run(this::openTheChest);
    }

    private boolean hasMap(Player player) {
        return items.has(player, PIRATES_TREASURE_MAP);
    }

    private void sellTheMap(Click click) {
        final Player player = click.player();
        if (quests.of(player, getClass()).mayBegin()
                && (player.getLevel() >= MIN_LEVEL)
                && items.exchange(player, Items.item(PIRATES_TREASURE_MAP, 1), Items.adena(PRICE_OF_THE_MAP))
                        .isDone()) {
            click.open("30890-05.htm");
        }
    }

    private void handOverTheMap(QuestClick click) {
        items.take(click.player(), PIRATES_TREASURE_MAP, 1);
        click.open("30890-07.htm");
    }

    private void openTheChest(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, THIEF_KEY, 1)) {
            click.open("31148-03.html");
            return;
        }

        click.progress().finishRepeatable();
        long adena = 0;
        for (Draw draw : TREASURE) {
            final Map.Entry<Integer, ItemHolder> prize =
                    draw.prizesBelow().higherEntry(ClockBridge.random().nextInt(draw.range()));
            if (prize == null) {
                adena += draw.adenaOtherwise();
            } else {
                items.reward(player, prize.getValue().getId(), prize.getValue().getCount());
            }
        }
        items.rewardAdena(player, adena);
        click.open("31148-02.html");
    }

    private static NavigableMap<Integer, ItemHolder> prizes(Map<Integer, ItemHolder> byBound) {
        return new TreeMap<>(byBound);
    }
}
