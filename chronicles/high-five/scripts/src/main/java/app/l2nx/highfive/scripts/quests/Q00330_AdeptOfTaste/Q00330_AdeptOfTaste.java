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
package app.l2nx.highfive.scripts.quests.Q00330_AdeptOfTaste;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Adept Of Taste (330)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00330_AdeptOfTaste implements Script {
    // NPCs
    private static final int ACCESSORY_MERCHANT_SONIA = 30062;
    private static final int PRIESTESS_GLYVKA = 30067;
    private static final int MAGISTER_ROLLANT = 30069;
    private static final int GUARD_JACOB = 30073;
    private static final int GROCER_PANO = 30078;
    private static final int MAGISTER_MIRIEN = 30461;
    private static final int JONAS = 30469;

    // Items
    private static final int INGREDIENT_LIST = 1420;
    private static final int SONIAS_BOTANY_BOOK = 1421;
    private static final int RED_MANDRAGORA_ROOT = 1422;
    private static final int WHITE_MANDRAGORA_ROOT = 1423;
    private static final int RED_MANDRAGORA_SAP = 1424;
    private static final int WHITE_MANDRAGORA_SAP = 1425;
    private static final int JACOBS_INSECT_BOOK = 1426;
    private static final int NECTAR = 1427;
    private static final int ROYAL_JELLY = 1428;
    private static final int HONEY = 1429;
    private static final int GOLDEN_HONEY = 1430;
    private static final int PANOS_CONTRACT = 1431;
    private static final int HOBGOBLIN_AMULET = 1432;
    private static final int DIONIAN_POTATO = 1433;
    private static final int GLYVKAS_BOTANY_BOOK = 1434;
    private static final int GREEN_MARSH_MOSS = 1435;
    private static final int BROWN_MARSH_MOSS = 1436;
    private static final int GREEN_MOSS_BUNDLE = 1437;
    private static final int BROWN_MOSS_BUNDLE = 1438;
    private static final int ROLLANTS_CREATURE_BOOK = 1439;
    private static final int BODY_OF_MONSTER_EYE = 1440;
    private static final int MONSTER_EYE_MEAT = 1441;
    private static final int JONASS_1ST_STEAK_DISH = 1442;
    private static final int JONASS_2ND_STEAK_DISH = 1443;
    private static final int JONASS_3RD_STEAK_DISH = 1444;
    private static final int JONASS_4TH_STEAK_DISH = 1445;
    private static final int JONASS_5TH_STEAK_DISH = 1446;
    private static final int MIRIENS_REVIEW_1 = 1447;
    private static final int MIRIENS_REVIEW_2 = 1448;
    private static final int MIRIENS_REVIEW_3 = 1449;
    private static final int MIRIENS_REVIEW_4 = 1450;
    private static final int MIRIENS_REVIEW_5 = 1451;

    // Reward
    private static final int JONASS_SALAD_RECIPE = 1455;
    private static final int JONASS_SAUCE_RECIPE = 1456;
    private static final int JONASS_STEAK_RECIPE = 1457;

    // Monster
    private static final int HOBGOBLIN = 20147;
    private static final int MANDRAGORA_SPROUT1 = 20154;
    private static final int MANDRAGORA_SAPLING = 20155;
    private static final int MANDRAGORA_BLOSSOM = 20156;
    private static final int BLOODY_BEE = 20204;
    private static final int MANDRAGORA_SPROUT2 = 20223;
    private static final int GRAY_ANT = 20226;
    private static final int GIANT_CRIMSON_ANT = 20228;
    private static final int STINGER_WASP = 20229;
    private static final int MONSTER_EYE_SEARCHER = 20265;
    private static final int MONSTER_EYE_GAZER = 20266;

    // Misc
    private static final int MIN_LEVEL = 24;

    private static final int INGREDIENTS = 5;
    private static final int[] FINE_INGREDIENTS = {WHITE_MANDRAGORA_SAP, GOLDEN_HONEY, BROWN_MOSS_BUNDLE};
    private static final int[] ALL_INGREDIENTS = {
        RED_MANDRAGORA_SAP,
        WHITE_MANDRAGORA_SAP,
        HONEY,
        GOLDEN_HONEY,
        DIONIAN_POTATO,
        GREEN_MOSS_BUNDLE,
        BROWN_MOSS_BUNDLE,
        MONSTER_EYE_MEAT
    };
    private static final double CHANCE_OF_A_BETTER_DISH = 0.5;

    private static final Harvest MANDRAGORA = Harvest.builder()
            .npc(ACCESSORY_MERCHANT_SONIA)
            .book(SONIAS_BOTANY_BOOK)
            .plain(RED_MANDRAGORA_ROOT)
            .plainCount(40)
            .fine(WHITE_MANDRAGORA_ROOT)
            .fineCount(40)
            .fineFillsUp(true)
            .ingredient(RED_MANDRAGORA_SAP)
            .fineIngredient(WHITE_MANDRAGORA_SAP)
            .build();
    private static final Harvest MOSS = Harvest.builder()
            .npc(PRIESTESS_GLYVKA)
            .book(GLYVKAS_BOTANY_BOOK)
            .plain(GREEN_MARSH_MOSS)
            .plainCount(20)
            .fine(BROWN_MARSH_MOSS)
            .fineCount(20)
            .fineFillsUp(true)
            .ingredient(GREEN_MOSS_BUNDLE)
            .fineIngredient(BROWN_MOSS_BUNDLE)
            .build();
    private static final Harvest NECTAR_AND_JELLY = Harvest.builder()
            .npc(GUARD_JACOB)
            .book(JACOBS_INSECT_BOOK)
            .plain(NECTAR)
            .plainCount(20)
            .fine(ROYAL_JELLY)
            .fineCount(10)
            .ingredient(HONEY)
            .fineIngredient(GOLDEN_HONEY)
            .build();

    private static final Hunt AMULETS = Hunt.builder()
            .npc(GROCER_PANO)
            .paper(PANOS_CONTRACT)
            .trophy(HOBGOBLIN_AMULET)
            .count(30)
            .ingredient(DIONIAN_POTATO)
            .build();
    private static final Hunt MONSTER_EYES = Hunt.builder()
            .npc(MAGISTER_ROLLANT)
            .paper(ROLLANTS_CREATURE_BOOK)
            .trophy(BODY_OF_MONSTER_EYE)
            .count(30)
            .ingredient(MONSTER_EYE_MEAT)
            .build();

    /** From the worst to the best. */
    private static final List<Dish> DISHES = List.of(
            Dish.builder()
                    .number(1)
                    .item(JONASS_1ST_STEAK_DISH)
                    .review(MIRIENS_REVIEW_1)
                    .adena(10_000)
                    .build(),
            Dish.builder()
                    .number(2)
                    .item(JONASS_2ND_STEAK_DISH)
                    .review(MIRIENS_REVIEW_2)
                    .adena(14_870)
                    .build(),
            Dish.builder()
                    .number(3)
                    .item(JONASS_3RD_STEAK_DISH)
                    .review(MIRIENS_REVIEW_3)
                    .adena(6_490)
                    .recipe(JONASS_SALAD_RECIPE)
                    .build(),
            Dish.builder()
                    .number(4)
                    .item(JONASS_4TH_STEAK_DISH)
                    .review(MIRIENS_REVIEW_4)
                    .adena(12_220)
                    .recipe(JONASS_SAUCE_RECIPE)
                    .build(),
            Dish.builder()
                    .number(5)
                    .item(JONASS_5TH_STEAK_DISH)
                    .review(MIRIENS_REVIEW_5)
                    .adena(16_540)
                    .recipe(JONASS_STEAK_RECIPE)
                    .build());

    private final Quests quests;
    private final Items items;

    /**
     * An NPC who makes a plain ingredient, or a fine one for who has brought enough of the rare trophy.
     *
     * @param fineFillsUp whether the rare trophy counts for the plain ingredient as well
     */
    @Builder(toBuilder = true)
    private record Harvest(
            int npc,
            int book,
            int plain,
            int plainCount,
            int fine,
            int fineCount,
            boolean fineFillsUp,
            int ingredient,
            int fineIngredient) {
        String page(String ending) {
            return npc + ending;
        }
    }

    /** An NPC who makes an ingredient of one trophy. */
    @Builder(toBuilder = true)
    private record Hunt(int npc, int paper, int trophy, int count, int ingredient) {
        String page(String ending) {
            return npc + ending;
        }
    }

    /**
     * What Jonas cooks, the review Mirien writes of it, and what the player gets for that.
     *
     * @param recipe {@code null} for none
     */
    @Builder(toBuilder = true)
    private record Dish(int number, int item, int review, int adena, Integer recipe) {
        String page(String beginning) {
            return beginning + number + ".html";
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 330)
                .items(
                        INGREDIENT_LIST,
                        SONIAS_BOTANY_BOOK,
                        RED_MANDRAGORA_ROOT,
                        WHITE_MANDRAGORA_ROOT,
                        RED_MANDRAGORA_SAP,
                        WHITE_MANDRAGORA_SAP,
                        JACOBS_INSECT_BOOK,
                        NECTAR,
                        ROYAL_JELLY,
                        HONEY,
                        GOLDEN_HONEY,
                        PANOS_CONTRACT,
                        HOBGOBLIN_AMULET,
                        DIONIAN_POTATO,
                        GLYVKAS_BOTANY_BOOK,
                        GREEN_MARSH_MOSS,
                        BROWN_MARSH_MOSS,
                        GREEN_MOSS_BUNDLE,
                        BROWN_MOSS_BUNDLE,
                        ROLLANTS_CREATURE_BOOK,
                        BODY_OF_MONSTER_EYE,
                        MONSTER_EYE_MEAT,
                        JONASS_1ST_STEAK_DISH,
                        JONASS_2ND_STEAK_DISH,
                        JONASS_3RD_STEAK_DISH,
                        JONASS_4TH_STEAK_DISH,
                        JONASS_5TH_STEAK_DISH,
                        MIRIENS_REVIEW_1,
                        MIRIENS_REVIEW_2,
                        MIRIENS_REVIEW_3,
                        MIRIENS_REVIEW_4,
                        MIRIENS_REVIEW_5);

        quest.start(JONAS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30469-01.htm")
                .offer("30469-02.htm")
                .accept("30469-03.htm", click -> {
                    items.give(click.player(), INGREDIENT_LIST, 1);
                    click.open("30469-03.htm");
                });
        quest.talk(JONAS).atAnyStep().run(this::talkToJonas);
        quest.link(
                        JONAS,
                        "30469-04.html",
                        "30469-04t1.html",
                        "30469-04t2.html",
                        "30469-04t3.html",
                        "30469-04t4.html",
                        "30469-04t5.html")
                .atAnyStep()
                .open();
        quest.talk(MAGISTER_MIRIEN).atAnyStep().run(this::talkToMirien);

        registerHarvest(quest, MANDRAGORA);
        harvest(quest, MANDRAGORA, 0.7, 0.07, MANDRAGORA_SPROUT1, MANDRAGORA_SPROUT2);
        harvest(quest, MANDRAGORA, 0.77, 0.08, MANDRAGORA_SAPLING);
        harvest(quest, MANDRAGORA, 0.87, 0.09, MANDRAGORA_BLOSSOM);

        registerHarvest(quest, MOSS);
        harvest(quest, MOSS, 0.87, 0.09, GRAY_ANT);
        harvest(quest, MOSS, 0.9, 0.1, GIANT_CRIMSON_ANT);

        registerHarvest(quest, NECTAR_AND_JELLY);
        harvest(quest, NECTAR_AND_JELLY, 0.8, 0.15, BLOODY_BEE);
        harvest(quest, NECTAR_AND_JELLY, 0.92, 0.08, STINGER_WASP);

        quest.talk(AMULETS.npc()).atAnyStep().run(talk -> talkAboutTheHunt(talk, AMULETS));
        quest.kill(HOBGOBLIN).atAnyStep().byKiller().run(kill -> collectForTheHunt(kill, AMULETS, 1));

        quest.talk(MONSTER_EYES.npc()).atAnyStep().run(talk -> talkAboutTheHunt(talk, MONSTER_EYES));
        quest.kill(MONSTER_EYE_SEARCHER).atAnyStep().byKiller().run(this::cutUpASearcher);
        quest.kill(MONSTER_EYE_GAZER).atAnyStep().byKiller().run(this::cutUpAGazer);
    }

    private void registerHarvest(QuestRegistration quest, Harvest harvest) {
        quest.talk(harvest.npc()).atAnyStep().run(talk -> talkAboutTheHarvest(talk, harvest));
        quest.link(harvest.npc(), harvest.page("-04.html")).atAnyStep().open();
        quest.link(harvest.npc(), harvest.page("-05.html"))
                .atAnyStep()
                .run(click -> settleForThePlainIngredient(click, harvest));
    }

    private void harvest(QuestRegistration quest, Harvest harvest, double chance, double chanceOfFine, int... prey) {
        quest.kill(prey).atAnyStep().byKiller().run(kill -> {
            if (!items.has(kill.player(), harvest.book())) {
                return;
            }

            // One roll for both: a champion would raise the chance of each, and the fine one would never come.
            final double roll = ClockBridge.random().nextDouble();
            if (roll < chance) {
                items.collect(kill.player(), kill.npc(), harvest.plain(), 1, harvest.plainCount());
            } else if (roll < (chance + chanceOfFine)) {
                items.collect(kill.player(), kill.npc(), harvest.fine(), 1, harvest.fineCount());
            }
        });
    }

    private void cutUpASearcher(QuestKill kill) {
        final double roll = ClockBridge.random().nextDouble();
        if (roll < 0.77) {
            collectForTheHunt(kill, MONSTER_EYES, 2);
        } else if (roll < 0.97) {
            collectForTheHunt(kill, MONSTER_EYES, 3);
        }
    }

    private void cutUpAGazer(QuestKill kill) {
        collectForTheHunt(kill, MONSTER_EYES, ClockBridge.random().nextDouble() < 0.7 ? 1 : 2);
    }

    private void collectForTheHunt(QuestKill kill, Hunt hunt, int count) {
        if (items.has(kill.player(), hunt.paper())) {
            items.collect(kill.player(), kill.npc(), hunt.trophy(), count, hunt.count());
        }
    }

    private void talkAboutTheHarvest(QuestTalk talk, Harvest harvest) {
        final Player player = talk.player();
        if (!needsIngredients(player)) {
            talk.openNothingHere();
        } else if (items.has(player, harvest.ingredient()) || items.has(player, harvest.fineIngredient())) {
            talk.open(harvest.page("-07.html"));
        } else if (!items.has(player, harvest.book())) {
            items.give(player, harvest.book(), 1);
            talk.open(harvest.page("-01.html"));
        } else if (!isEnough(player, harvest)) {
            talk.open(harvest.page("-02.html"));
        } else if (isFine(player, harvest)) {
            bringTheHarvest(player, harvest, harvest.fineIngredient());
            talk.open(harvest.page("-06.html"));
        } else {
            talk.open(harvest.page("-03.html"));
        }
    }

    private void settleForThePlainIngredient(QuestClick click, Harvest harvest) {
        final Player player = click.player();
        if (items.has(player, harvest.book()) && isEnough(player, harvest) && !isFine(player, harvest)) {
            bringTheHarvest(player, harvest, harvest.ingredient());
            click.open(harvest.page("-05.html"));
        }
    }

    private void bringTheHarvest(Player player, Harvest harvest, int ingredient) {
        items.takeAll(player, harvest.book(), harvest.plain(), harvest.fine());
        items.give(player, ingredient, 1);
    }

    private void talkAboutTheHunt(QuestTalk talk, Hunt hunt) {
        final Player player = talk.player();
        if (!needsIngredients(player)) {
            talk.openNothingHere();
        } else if (items.has(player, hunt.ingredient())) {
            talk.open(hunt.page("-04.html"));
        } else if (!items.has(player, hunt.paper())) {
            items.give(player, hunt.paper(), 1);
            talk.open(hunt.page("-01.html"));
        } else if (items.count(player, hunt.trophy()) < hunt.count()) {
            talk.open(hunt.page("-02.html"));
        } else {
            items.takeAll(player, hunt.paper(), hunt.trophy());
            items.give(player, hunt.ingredient(), 1);
            talk.open(hunt.page("-03.html"));
        }
    }

    private void talkToJonas(QuestTalk talk) {
        final Player player = talk.player();
        final Optional<Dish> reviewed = reviewedDish(player);
        if (reviewed.isPresent()) {
            reward(talk, reviewed.get());
        } else if (servedDish(player).isPresent()) {
            talk.open("30469-06.html");
        } else if (kindsOf(player, ALL_INGREDIENTS) < INGREDIENTS) {
            talk.open("30469-04.html");
        } else {
            cook(talk);
        }
    }

    private void cook(QuestTalk talk) {
        final Player player = talk.player();
        final int fineIngredients = kindsOf(player, FINE_INGREDIENTS);
        final boolean better = ClockBridge.random().nextDouble() < CHANCE_OF_A_BETTER_DISH;
        final Dish dish = DISHES.get(better ? fineIngredients + 1 : fineIngredients);

        items.takeAll(player, INGREDIENT_LIST);
        items.takeAll(player, ALL_INGREDIENTS);
        items.give(player, dish.item(), 1);
        if (dish.equals(DISHES.getLast())) {
            player.tell(new SoundPlayed("ItemSound.quest_jackpot"));
        }
        talk.open(dish.page("30469-05t"));
    }

    private void talkToMirien(QuestTalk talk) {
        final Player player = talk.player();
        final Optional<Dish> served = servedDish(player);
        if (reviewedDish(player).isPresent()) {
            talk.open("30461-04.html");
        } else if (served.isPresent()) {
            final Dish dish = served.get();
            items.takeAll(player, dish.item());
            items.give(player, dish.review(), 1);
            talk.open(dish.page("30461-02t"));
        } else {
            talk.open("30461-01.html");
        }
    }

    private void reward(QuestTalk talk, Dish dish) {
        items.rewardAdena(talk.player(), dish.adena());
        if (dish.recipe() != null) {
            items.give(talk.player(), dish.recipe(), 1);
        }
        talk.progress().finishRepeatable();
        talk.open(dish.page("30469-06t"));
    }

    private Optional<Dish> servedDish(Player player) {
        return DISHES.stream().filter(dish -> items.has(player, dish.item())).findFirst();
    }

    private Optional<Dish> reviewedDish(Player player) {
        return DISHES.stream().filter(dish -> items.has(player, dish.review())).findFirst();
    }

    private boolean needsIngredients(Player player) {
        return (kindsOf(player, ALL_INGREDIENTS) < INGREDIENTS)
                && servedDish(player).isEmpty()
                && reviewedDish(player).isEmpty();
    }

    private boolean isEnough(Player player, Harvest harvest) {
        final long plain = items.count(player, harvest.plain());
        return (harvest.fineFillsUp() ? plain + items.count(player, harvest.fine()) : plain) >= harvest.plainCount();
    }

    private boolean isFine(Player player, Harvest harvest) {
        return items.count(player, harvest.fine()) >= harvest.fineCount();
    }

    private int kindsOf(Player player, int... itemIds) {
        return (int) Arrays.stream(itemIds)
                .filter(itemId -> items.has(player, itemId))
                .count();
    }
}
