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
package app.l2nx.highfive.scripts.quests.Q00378_GrandFeast;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Grand Feast (378)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00378_GrandFeast implements Script {
    // NPC
    private static final int RANSPO = 30594;

    // Items
    private static final int JONAS_SALAD_RECIPE = 1455;
    private static final int JONAS_SAUCE_RECIPE = 1456;
    private static final int JONAS_STEAK_RECIPE = 1457;
    private static final int THEME_OF_THE_FEAST = 4421;
    private static final int OLD_WINE_15_YEAR = 5956;
    private static final int OLD_WINE_30_YEAR = 5957;
    private static final int OLD_WINE_60_YEAR = 5958;
    private static final int RITRONS_DESSERT_RECIPE = 5959;

    // Rewards
    private static final int CORAL_EARRING = 846;
    private static final int RED_CRESCENT_EARRING = 847;
    private static final int ENCHANTED_EARRING = 848;
    private static final int ENCHANTED_RING = 879;
    private static final int RING_OF_DEVOTION = 890;
    private static final int BLUE_DIAMOND_NECKLACE = 909;
    private static final int NECKLACE_OF_DEVOTION = 910;

    private static final Map<Menu, Reward> REWARDS = Map.of(
            menu(OLD_WINE_15_YEAR, JONAS_SALAD_RECIPE),
            Reward.builder().item(RED_CRESCENT_EARRING).count(1).adena(5_700).build(),
            menu(OLD_WINE_15_YEAR, JONAS_SAUCE_RECIPE),
            Reward.builder().item(CORAL_EARRING).count(2).adena(1_200).build(),
            menu(OLD_WINE_15_YEAR, JONAS_STEAK_RECIPE),
            Reward.builder().item(ENCHANTED_RING).count(1).adena(8_100).build(),
            menu(OLD_WINE_30_YEAR, JONAS_SALAD_RECIPE),
            Reward.builder().item(CORAL_EARRING).count(2).build(),
            menu(OLD_WINE_30_YEAR, JONAS_SAUCE_RECIPE),
            Reward.builder().item(ENCHANTED_RING).count(1).adena(6_900).build(),
            menu(OLD_WINE_30_YEAR, JONAS_STEAK_RECIPE),
            Reward.builder().item(NECKLACE_OF_DEVOTION).count(1).build(),
            menu(OLD_WINE_60_YEAR, JONAS_SALAD_RECIPE),
            Reward.builder().item(BLUE_DIAMOND_NECKLACE).count(1).adena(25_400).build(),
            menu(OLD_WINE_60_YEAR, JONAS_SAUCE_RECIPE),
            Reward.builder().item(RING_OF_DEVOTION).count(2).adena(8_500).build(),
            menu(OLD_WINE_60_YEAR, JONAS_STEAK_RECIPE),
            Reward.builder().item(ENCHANTED_EARRING).count(1).adena(2_200).build());

    /** Who was in the middle of the old quest has no menu on record. */
    private static final Menu PLAINEST_MENU = menu(OLD_WINE_15_YEAR, JONAS_SALAD_RECIPE);

    // Misc
    private static final int MIN_LEVEL = 20;

    private static final int FIND_WINE = 1;
    private static final int MUSIC_FOR_THE_FEAST = 2;
    private static final int OBTAIN_THE_SECRET_RECIPE = 3;
    private static final int OBTAIN_THE_DESSERT_RECIPE = 4;

    /** The item the player has brought. */
    private static final QuestCounter WINE = QuestCounter.named("wine");

    private static final QuestCounter MAIN_COURSE = QuestCounter.named("mainCourse");

    /** By the items of both. */
    @Builder(toBuilder = true)
    private record Menu(int wine, int mainCourse) {}

    /** @param adena 0 for none */
    @Builder(toBuilder = true)
    private record Reward(int item, long count, long adena) {}

    private final Quests quests;
    private final Items items;

    private static Menu menu(int wine, int mainCourse) {
        return Menu.builder().wine(wine).mainCourse(mainCourse).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 378);

        quest.start(RANSPO)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30594-03.html")
                .offer("30594-01.htm")
                .accept("30594-02.htm");

        quest.talk(RANSPO).atStep(FIND_WINE).open("30594-04.html");
        quest.link(RANSPO, "30594-09.html").atStep(FIND_WINE).open();
        quest.link(RANSPO, "30594-05.html").atStep(FIND_WINE).run(click -> serveWine(click, OLD_WINE_15_YEAR));
        quest.link(RANSPO, "30594-06.html").atStep(FIND_WINE).run(click -> serveWine(click, OLD_WINE_30_YEAR));
        quest.link(RANSPO, "30594-07.html").atStep(FIND_WINE).run(click -> serveWine(click, OLD_WINE_60_YEAR));

        quest.talk(RANSPO)
                .atStep(MUSIC_FOR_THE_FEAST)
                .run(talk ->
                        talk.open(items.has(talk.player(), THEME_OF_THE_FEAST) ? "30594-11.html" : "30594-10.html"));
        quest.link(RANSPO, "30594-12.html").atStep(MUSIC_FOR_THE_FEAST).run(this::handInTheScore);

        quest.talk(RANSPO).atStep(OBTAIN_THE_SECRET_RECIPE).open("30594-13.html");
        quest.link(RANSPO, "30594-18.html").atStep(OBTAIN_THE_SECRET_RECIPE).open();
        quest.link(RANSPO, "30594-14.html")
                .atStep(OBTAIN_THE_SECRET_RECIPE)
                .run(click -> serveMainCourse(click, JONAS_SALAD_RECIPE));
        quest.link(RANSPO, "30594-15.html")
                .atStep(OBTAIN_THE_SECRET_RECIPE)
                .run(click -> serveMainCourse(click, JONAS_SAUCE_RECIPE));
        quest.link(RANSPO, "30594-16.html")
                .atStep(OBTAIN_THE_SECRET_RECIPE)
                .run(click -> serveMainCourse(click, JONAS_STEAK_RECIPE));

        quest.talk(RANSPO).atStep(OBTAIN_THE_DESSERT_RECIPE).run(this::serveDessert);
    }

    private void serveWine(QuestClick click, int wine) {
        if (!items.take(click.player(), wine, 1)) {
            click.open("30594-08.html");
            return;
        }

        click.progress().set(WINE, wine);
        click.progress().advanceTo(MUSIC_FOR_THE_FEAST);
        click.open(
                switch (wine) {
                    case OLD_WINE_15_YEAR -> "30594-05.html";
                    case OLD_WINE_30_YEAR -> "30594-06.html";
                    default -> "30594-07.html";
                });
    }

    private void handInTheScore(QuestClick click) {
        if (!items.take(click.player(), THEME_OF_THE_FEAST, 1)) {
            click.open("30594-10.html");
            return;
        }

        click.progress().advanceTo(OBTAIN_THE_SECRET_RECIPE);
        click.open("30594-12.html");
    }

    private void serveMainCourse(QuestClick click, int recipe) {
        if (!items.take(click.player(), recipe, 1)) {
            click.open("30594-17.html");
            return;
        }

        click.progress().set(MAIN_COURSE, recipe);
        click.progress().advanceTo(OBTAIN_THE_DESSERT_RECIPE);
        click.open(
                switch (recipe) {
                    case JONAS_SALAD_RECIPE -> "30594-14.html";
                    case JONAS_SAUCE_RECIPE -> "30594-15.html";
                    default -> "30594-16.html";
                });
    }

    private void serveDessert(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, RITRONS_DESSERT_RECIPE, 1)) {
            talk.open("30594-19.html");
            return;
        }

        final QuestProgress progress = talk.progress();
        final Reward reward =
                REWARDS.getOrDefault(menu(progress.get(WINE), progress.get(MAIN_COURSE)), REWARDS.get(PLAINEST_MENU));
        items.give(player, reward.item(), reward.count());
        if (reward.adena() > 0) {
            items.rewardAdena(player, reward.adena());
        }
        progress.finishRepeatable();
        talk.open("30594-20.html");
    }
}
