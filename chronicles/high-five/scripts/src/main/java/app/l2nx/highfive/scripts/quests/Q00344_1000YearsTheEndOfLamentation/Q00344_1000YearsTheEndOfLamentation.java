/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00344_1000YearsTheEndOfLamentation;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * 1000 years, the End of Lamentation (344)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00344_1000YearsTheEndOfLamentation implements Script {
    // NPCs
    private static final int KAIEN = 30623;
    private static final int GARVARENTZ = 30704;
    private static final int GILMORE = 30754;
    private static final int RODEMAI = 30756;
    private static final int ORVEN = 30857;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_ARTICLES = Map.of(
            20236, 0.58, // Cave Servant
            20238, 0.75, // Cave Servant Warrior
            20237, 0.78, // Cave Servant Archer
            20239, 0.79, // Cave Servant Captain
            20240, 0.85, // Royal Cave Servant
            20272, 0.58, // Cave Servant
            20273, 0.78, // Cave Servant Archer
            20274, 0.75, // Cave Servant Warrior
            20275, 0.79, // Cave Servant Captain
            20276, 0.85); // Royal Cave Servant

    // Items
    private static final int ARTICLES = 4269;
    private static final int OLD_KEY = 4270;
    private static final int OLD_HILT = 4271;
    private static final int TOTEM_NECKLACE = 4272;
    private static final int CRUCIFIX = 4273;

    // The relics Gilmore may recognise, and what the descendants give for them
    private static final List<Relic> RELICS = List.of(
            Relic.builder()
                    .number(1)
                    .item(OLD_HILT)
                    .story("30754-11.html")
                    .descendant(KAIEN)
                    .rewards(new TreeMap<>(Map.of(
                            53, Items.item(1874, 25), // Oriharukon Ore
                            77, Items.item(1887, 10), // Varnish of Purity
                            99, Items.item(951, 1), // Scroll: Enchant Weapon (C-Grade)
                            100, Items.item(133, 1)))) // Raid Sword
                    .build(),
            Relic.builder()
                    .number(2)
                    .item(OLD_KEY)
                    .story("30754-10.html")
                    .descendant(RODEMAI)
                    .rewards(new TreeMap<>(Map.of(
                            40, Items.item(1879, 55), // Cokes
                            90, Items.item(951, 1), // Scroll: Enchant Weapon (C-Grade)
                            100, Items.item(885, 1)))) // Ring of Ages
                    .build(),
            Relic.builder()
                    .number(3)
                    .item(TOTEM_NECKLACE)
                    .story("30754-12.html")
                    .descendant(GARVARENTZ)
                    .rewards(new TreeMap<>(Map.of(
                            48, Items.item(1882, 70), // Leather
                            98, Items.item(1881, 50), // Coarse Bone Powder
                            100, Items.item(191, 1)))) // Heavy Doom Hammer
                    .build(),
            Relic.builder()
                    .number(4)
                    .item(CRUCIFIX)
                    .story("30754-13.html")
                    .descendant(ORVEN)
                    .rewards(new TreeMap<>(Map.of(
                            50, Items.item(1875, 19), // Stone of Purity
                            70, Items.item(952, 5), // Scroll: Enchant Armor (C-Grade)
                            100, Items.item(2437, 1)))) // Drake Leather Boots
                    .build());

    // Misc
    private static final int MIN_LEVEL = 48;
    private static final int NO_LIMIT = 0;
    private static final int ADENA_PER_ARTICLE = 60;
    /** So many articles bring a relic for certain, fewer with a chance of their part of it. */
    private static final int ARTICLES_PER_RELIC = 1000;

    private static final int COLLECT = 1;
    private static final int DELIVER = 2;

    /** The number of the last relic the player got: its descendant still knows them after the delivery. */
    private static final QuestCounter LAST_RELIC = QuestCounter.named("memoState");

    /**
     * @param story the page on which Gilmore says whose it was
     * @param rewards each below its bound out of 100
     */
    @Builder(toBuilder = true)
    private record Relic(
            int number, int item, String story, int descendant, NavigableMap<Integer, ItemHolder> rewards) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 344).items(ARTICLES, OLD_KEY, OLD_HILT, TOTEM_NECKLACE, CRUCIFIX);

        quest.start(GILMORE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30754-01.htm")
                .offer("30754-02.htm")
                .pages("30754-03.htm")
                .accept("30754-04.htm");
        quest.talk(GILMORE)
                .atStep(COLLECT)
                .run(talk -> talk.open(items.has(talk.player(), ARTICLES) ? "30754-06.html" : "30754-05.html"));
        quest.link(GILMORE, "30754-08.html").atStep(COLLECT).run(this::handOverTheArticles);
        quest.link(GILMORE, "30754-16.html").atStep(COLLECT).open();
        quest.link(GILMORE, "30754-17.html").atStep(COLLECT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30754-17.html");
        });
        quest.link(GILMORE, "relic_info").atStep(DELIVER).run(this::tellTheStory);
        quest.talk(GILMORE).atStep(DELIVER).run(this::askForTheRelic);
        RELICS.forEach(relic -> quest.talk(relic.descendant()).atAnyStep().run(talk -> deliver(talk, relic)));

        CHANCES_OF_ARTICLES.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), ARTICLES, 1, NO_LIMIT, chance)));
    }

    private void handOverTheArticles(QuestClick click) {
        final Player player = click.player();
        final long count = items.count(player, ARTICLES);
        if (count == 0) {
            click.open("30754-07.html");
            return;
        }

        items.takeAll(player, ARTICLES);
        if (ClockBridge.random().nextInt(ARTICLES_PER_RELIC) >= count) {
            items.rewardAdena(player, count * ADENA_PER_ARTICLE);
            click.open("30754-08.html");
            return;
        }

        final Relic relic = RELICS.get(ClockBridge.random().nextInt(RELICS.size()));
        click.progress().advanceTo(DELIVER);
        click.progress().set(LAST_RELIC, relic.number());
        items.give(player, relic.item(), 1);
        click.open("30754-09.html");
    }

    private void tellTheStory(QuestClick click) {
        RELICS.stream()
                .filter(relic -> relic.number() == click.progress().get(LAST_RELIC))
                .findFirst()
                .ifPresent(relic -> click.open(relic.story()));
    }

    private void askForTheRelic(QuestTalk talk) {
        if (RELICS.stream().anyMatch(relic -> items.has(talk.player(), relic.item()))) {
            talk.open("30754-14.html");
            return;
        }

        // The relic is lost: back to the hunt for another one.
        talk.progress().advanceQuietlyTo(COLLECT);
        talk.open("30754-15.html");
    }

    private void deliver(QuestTalk talk, Relic relic) {
        final Player player = talk.player();
        if (talk.progress().get(LAST_RELIC) != relic.number()) {
            talk.openNothingHere();
            return;
        }
        if (!items.has(player, relic.item())) {
            talk.open(relic.descendant() + "-02.html");
            return;
        }

        items.takeAll(player, relic.item());
        final ItemHolder reward =
                relic.rewards().higherEntry(ClockBridge.random().nextInt(100)).getValue();
        items.reward(player, reward.getId(), reward.getCount());
        talk.progress().advanceQuietlyTo(COLLECT);
        talk.open(relic.descendant() + "-01.html");
    }
}
