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
package app.l2nx.highfive.scripts.quests.Q00299_GatherIngredientsForPie;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;

/**
 * Gather Ingredients for Pie (299)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00299_GatherIngredientsForPie implements Script {
    // NPCs
    private static final int LARS = 30063;
    private static final int BRIGHT = 30466;
    private static final int EMILLY = 30620;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_POUCH = Map.of(
            20934, 0.7, // Wasp Worker
            20935, 0.77); // Wasp Leader

    // Items
    private static final int FRUIT_BASKET = 7136;
    private static final int AVELLAN_SPICE = 7137;
    private static final int HONEY_POUCH = 7138;

    // Rewards, each below its bound out of 1000
    private static final NavigableMap<Integer, ItemHolder> REWARDS = new TreeMap<>(Map.of(
            400, Items.adena(2500),
            550, Items.item(1865, 50), // Varnish
            700, Items.item(1870, 50), // Coal
            850, Items.item(1869, 50), // Iron Ore
            1000, Items.item(1871, 50))); // Charcoal

    // Misc
    private static final int MIN_LEVEL = 34;
    private static final int POUCHES = 100;

    private static final int COLLECTING_HONEY = 1;
    private static final int HONEY_COLLECTED = 2;
    private static final int FETCH_THE_SPICES = 3;
    private static final int DELIVER_THE_SPICES = 4;
    private static final int FETCH_THE_FRUIT_BASKET = 5;
    private static final int DELIVER_THE_FRUIT_BASKET = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 299).items(FRUIT_BASKET, HONEY_POUCH, AVELLAN_SPICE);

        quest.start(EMILLY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30620-02.htm")
                .offer("30620-01.htm")
                .accept("30620-03.htm");

        quest.talk(EMILLY).atStep(COLLECTING_HONEY).open("30620-05.html");
        quest.talk(EMILLY).atStep(HONEY_COLLECTED).open("30620-04.html");
        quest.talk(EMILLY).atStep(FETCH_THE_SPICES).open("30620-08.html");
        quest.talk(EMILLY).atStep(DELIVER_THE_SPICES).open("30620-09.html");
        quest.talk(EMILLY).atStep(FETCH_THE_FRUIT_BASKET).open("30620-12.html");
        quest.talk(EMILLY).atStep(DELIVER_THE_FRUIT_BASKET).open("30620-13.html");
        quest.talk(LARS).atStep(FETCH_THE_SPICES).open("30063-01.html");
        quest.talk(LARS).atStep(DELIVER_THE_SPICES).open("30063-03.html");
        quest.giveAgain(items, LARS, AVELLAN_SPICE, DELIVER_THE_SPICES);
        quest.talk(BRIGHT).atStep(FETCH_THE_FRUIT_BASKET).open("30466-01.html");
        quest.talk(BRIGHT).atStep(DELIVER_THE_FRUIT_BASKET).open("30466-03.html");
        quest.giveAgain(items, BRIGHT, FRUIT_BASKET, DELIVER_THE_FRUIT_BASKET);

        quest.link(LARS, "30063-02.html").atStep(FETCH_THE_SPICES).run(click -> {
            items.give(click.player(), AVELLAN_SPICE, 1);
            click.progress().advanceTo(DELIVER_THE_SPICES);
            click.open("30063-02.html");
        });
        quest.link(BRIGHT, "30466-02.html").atStep(FETCH_THE_FRUIT_BASKET).run(click -> {
            items.give(click.player(), FRUIT_BASKET, 1);
            click.progress().advanceTo(DELIVER_THE_FRUIT_BASKET);
            click.open("30466-02.html");
        });
        quest.link(EMILLY, "30620-06.html").atStep(HONEY_COLLECTED).run(this::takeHoney);
        quest.link(EMILLY, "30620-10.html").atStep(DELIVER_THE_SPICES).run(this::takeSpice);
        quest.link(EMILLY, "30620-14.html").atStep(DELIVER_THE_FRUIT_BASKET).run(this::reward);

        CHANCES_OF_A_POUCH.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECTING_HONEY, HONEY_COLLECTED)
                .byRandomMember(player -> items.count(player, HONEY_POUCH) < POUCHES)
                .run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), HONEY_POUCH, 1, 2, POUCHES, chance, true)) {
            kill.progress().advanceQuietlyTo(HONEY_COLLECTED);
        }
    }

    private void takeHoney(QuestClick click) {
        if (items.count(click.player(), HONEY_POUCH) < POUCHES) {
            click.open("30620-07.html");
            return;
        }

        items.takeAll(click.player(), HONEY_POUCH);
        click.progress().advanceTo(FETCH_THE_SPICES);
        click.open("30620-06.html");
    }

    private void takeSpice(QuestClick click) {
        if (!items.has(click.player(), AVELLAN_SPICE)) {
            click.open("30620-11.html");
            return;
        }

        items.takeAll(click.player(), AVELLAN_SPICE);
        click.progress().advanceTo(FETCH_THE_FRUIT_BASKET);
        click.open("30620-10.html");
    }

    private void reward(QuestClick click) {
        if (!items.has(click.player(), FRUIT_BASKET)) {
            click.open("30620-15.html");
            return;
        }

        final ItemHolder reward =
                REWARDS.higherEntry(ClockBridge.random().nextInt(1000)).getValue();
        items.reward(click.player(), reward.getId(), reward.getCount());
        click.progress().finishRepeatable();
        click.open("30620-14.html");
    }
}
