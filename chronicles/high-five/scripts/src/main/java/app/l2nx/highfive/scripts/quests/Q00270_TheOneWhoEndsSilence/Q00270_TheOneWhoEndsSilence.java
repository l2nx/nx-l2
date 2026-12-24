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
package app.l2nx.highfive.scripts.quests.Q00270_TheOneWhoEndsSilence;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10288_SecretMission.Q10288_SecretMission;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The One Who Ends Silence (270)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00270_TheOneWhoEndsSilence implements Script {
    // NPC
    private static final int FAKE_GREYMORE = 32757;

    // Monsters, with the chance of a rag in a thousand
    private static final Map<Integer, Integer> CHANCES_OF_A_RAG = Map.of(
            22790, 57, // Seeker Solina
            22791, 55, // Savior Solina
            22793, 59, // Ascetic Solina
            22794, 698, // Divinity Judge
            22795, 735, // Divinity Manager
            22796, 903, // Divinity Supervisor
            22797, 811); // Divinity Worshipper

    /** These always drop a rag; the number is the chance of a second one in a thousand. */
    private static final Map<Integer, Integer> CHANCES_OF_A_SECOND_RAG = Map.of(
            22798, 884, // Divinity Protector
            22799, 893, // Divinity Fighter
            22800, 953); // Divinity Magus

    // Items
    private static final int TATTERED_MONK_CLOTHES = 15526;

    // Rewards: nine of each, numbered in a row
    private static final int FIRST_RECIPE = 10373;
    private static final int FIRST_PART = 10397;
    private static final int KINDS = 9;

    /** The scroll by a draw: each is taken below its bound, and the last bound is the range of the draw. */
    private static final NavigableMap<Integer, Integer> SCROLLS_OF_THE_FIRST_KIND =
            new TreeMap<>(Map.of(1, 5593, 28, 5594, 61, 5595, 100, 9898));

    private static final NavigableMap<Integer, Integer> SCROLLS_OF_THE_SECOND_KIND =
            new TreeMap<>(Map.of(20, 5593, 40, 5594, 70, 5595, 100, 9898));

    private static final NavigableMap<Integer, Integer> SCROLLS_OF_THE_THIRD_KIND =
            new TreeMap<>(Map.of(242, 5593, 486, 5594, 742, 5595, 1000, 9898));

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 270).items(TATTERED_MONK_CLOTHES);

        quest.start(FAKE_GREYMORE)
                .requires(this::isReady, "32757-03.html")
                .offer("32757-01.htm")
                .pages("32757-02.htm")
                .acceptAndShowAgain("32757-04.html");
        quest.talk(FAKE_GREYMORE).atStep(COLLECT).open("32757-05.html");
        quest.link(FAKE_GREYMORE, "32757-08.html").atStep(COLLECT).run(this::showTheExchange);
        quest.link(FAKE_GREYMORE, "exit1").atStep(COLLECT).run(this::askToQuit);
        quest.link(FAKE_GREYMORE, "exit2").atStep(COLLECT).run(this::quit);

        trade(quest, "rags100", 100, this::payForAHundred);
        trade(quest, "rags200", 200, this::payForTwoHundred);
        trade(quest, "rags300", 300, this::payForThreeHundred);
        trade(quest, "rags400", 400, this::payForFourHundred);
        trade(quest, "rags500", 500, this::payForFiveHundred);

        CHANCES_OF_A_RAG.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> dropARag(kill, chance)));
        CHANCES_OF_A_SECOND_RAG.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> dropRags(kill, chance)));
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10288_SecretMission.class).isCompleted();
    }

    private void showTheExchange(QuestClick click) {
        final long rags = items.count(click.player(), TATTERED_MONK_CLOTHES);
        if (rags == 0) {
            click.open("32757-06.html");
        } else if (rags < 100) {
            click.open("32757-07.html");
        } else {
            click.open("32757-08.html");
        }
    }

    private void askToQuit(QuestClick click) {
        if (items.has(click.player(), TATTERED_MONK_CLOTHES)) {
            click.open("32757-12.html");
        } else {
            quit(click);
        }
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32757-13.html");
    }

    private void trade(QuestRegistration quest, String link, int price, Consumer<Player> payment) {
        quest.link(FAKE_GREYMORE, link).atStep(COLLECT).run(click -> {
            final Player player = click.player();
            if (items.count(player, TATTERED_MONK_CLOTHES) < price) {
                click.open("32757-10.html");
                return;
            }

            payment.accept(player);
            items.take(player, TATTERED_MONK_CLOTHES, price);
            quests.playMilestone(player);
            click.open("32757-09.html");
        });
    }

    private void payForAHundred(Player player) {
        if (draw(10) < 5) {
            giveRecipeOrPart(player, 438);
        } else {
            giveScroll(player, SCROLLS_OF_THE_FIRST_KIND);
        }
    }

    private void payForTwoHundred(Player player) {
        giveRecipeOrPart(player, 549);
        giveScroll(player, SCROLLS_OF_THE_SECOND_KIND);
    }

    private void payForThreeHundred(Player player) {
        giveOneOfTheKinds(player, FIRST_RECIPE);
        giveOneOfTheKinds(player, FIRST_PART);
        giveScroll(player, SCROLLS_OF_THE_THIRD_KIND);
    }

    private void payForFourHundred(Player player) {
        payForThreeHundred(player);
        payForAHundred(player);
    }

    private void payForFiveHundred(Player player) {
        payForThreeHundred(player);
        payForTwoHundred(player);
    }

    /** @param chanceOfARecipe in a thousand, else it is a part */
    private void giveRecipeOrPart(Player player, int chanceOfARecipe) {
        giveOneOfTheKinds(player, draw(1000) < chanceOfARecipe ? FIRST_RECIPE : FIRST_PART);
    }

    private void giveOneOfTheKinds(Player player, int firstOfTheKinds) {
        items.give(player, firstOfTheKinds + draw(KINDS), 1);
    }

    private void giveScroll(Player player, NavigableMap<Integer, Integer> scrolls) {
        items.give(player, scrolls.higherEntry(draw(scrolls.lastKey())).getValue(), 1);
    }

    private static int draw(int bound) {
        return ClockBridge.random().nextInt(bound);
    }

    private void dropARag(QuestKill kill, int chance) {
        items.collect(kill.player(), kill.npc(), TATTERED_MONK_CLOTHES, 1, NO_LIMIT, chance / 1000.0);
    }

    private void dropRags(QuestKill kill, int chanceOfASecond) {
        final int count = draw(1000) < chanceOfASecond ? 2 : 1;
        items.collect(kill.player(), kill.npc(), TATTERED_MONK_CLOTHES, count, NO_LIMIT);
    }
}
