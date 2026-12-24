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
package app.l2nx.highfive.scripts.quests.Q00617_GatherTheFlames;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Gather the Flames (617)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00617_GatherTheFlames implements Script {
    // NPCs
    private static final int HILDA = 31271;
    private static final int VULCAN = 31539;
    private static final int ROONEY = 32049;

    // Item
    private static final int TORCH = 7264;

    // Reward
    private static final List<Integer> RECIPES = List.of(6881, 6883, 6885, 6887, 6891, 6893, 6895, 6897, 6899, 7580);

    // Monsters, with the chances in a thousand of a second torch
    private static final Map<Integer, Integer> CHANCES_OF_TWO = Map.ofEntries(
            Map.entry(22634, 639),
            Map.entry(22635, 611),
            Map.entry(22636, 649),
            Map.entry(22637, 639),
            Map.entry(22638, 639),
            Map.entry(22639, 645),
            Map.entry(22640, 559),
            Map.entry(22641, 588),
            Map.entry(22642, 537),
            Map.entry(22643, 618),
            Map.entry(22644, 633),
            Map.entry(22645, 550),
            Map.entry(22646, 593),
            Map.entry(22647, 688),
            Map.entry(22648, 632),
            Map.entry(22649, 685));

    // Misc
    private static final int MIN_LEVEL = 74;
    private static final int TORCHES_FOR_ANY_RECIPE = 1000;
    private static final int TORCHES_FOR_A_CHOSEN_RECIPE = 1200;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 617).items(TORCH);

        quest.start(HILDA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31271-02.htm")
                .offer("31271-01.htm")
                .accept("31271-03.htm");
        quest.start(VULCAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31539-02.htm")
                .offer("31539-01.htm")
                .accept("31539-03.htm");
        quest.talk(HILDA).atAnyStep().open("31271-04.html");
        quest.talk(VULCAN).atAnyStep().run(this::countForVulcan);
        quest.talk(ROONEY).atAnyStep().run(this::countForRooney);

        quest.link(VULCAN, "31539-04.html", "31539-06.html").atAnyStep().open();
        quest.link(VULCAN, "31539-07.html").atAnyStep().run(this::exchangeForAnyRecipe);
        quest.link(VULCAN, "31539-08.html").atAnyStep().run(this::giveUp);
        quest.link(ROONEY, "32049-02.html").atAnyStep().open();
        for (int recipe : RECIPES) {
            final String page = (recipe == 6881) || (recipe == 6887) ? "32049-03.html" : "32049-04.html";
            quest.link(ROONEY, String.valueOf(recipe))
                    .atAnyStep()
                    .run(click -> exchange(click, TORCHES_FOR_A_CHOSEN_RECIPE, recipe, page));
        }

        CHANCES_OF_TWO.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void countForVulcan(QuestTalk talk) {
        talk.open(items.count(talk.player(), TORCH) >= TORCHES_FOR_ANY_RECIPE ? "31539-04.html" : "31539-05.html");
    }

    private void countForRooney(QuestTalk talk) {
        talk.open(items.count(talk.player(), TORCH) >= TORCHES_FOR_A_CHOSEN_RECIPE ? "32049-02.html" : "32049-01.html");
    }

    private void exchangeForAnyRecipe(QuestClick click) {
        final int recipe = RECIPES.get(ClockBridge.random().nextInt(RECIPES.size()));
        exchange(click, TORCHES_FOR_ANY_RECIPE, recipe, "31539-07.html");
    }

    private void exchange(QuestClick click, int torches, int recipe, String page) {
        if (items.count(click.player(), TORCH) < torches) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), recipe, 1);
        items.take(click.player(), TORCH, torches);
        click.open(page);
    }

    private void giveUp(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31539-08.html");
    }

    private void collect(QuestKill kill, int chanceOfTwo) {
        final int torches = ClockBridge.random().nextInt(1000) < chanceOfTwo ? 2 : 1;
        items.collect(kill.player(), kill.npc(), TORCH, torches, NO_LIMIT);
    }
}
