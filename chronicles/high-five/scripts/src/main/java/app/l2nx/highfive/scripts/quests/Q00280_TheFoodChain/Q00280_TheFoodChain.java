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
package app.l2nx.highfive.scripts.quests.Q00280_TheFoodChain;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Food Chain (280)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00280_TheFoodChain implements Script {
    // Npc
    private static final int BIXON = 32175;

    // Items
    private static final int GREY_KELTIR_TOOTH = 9809;
    private static final int BLACK_WOLF_TOOTH = 9810;

    // Monsters
    private static final Map<Integer, Teeth> MONSTERS = Map.of(
            22229, Teeth.builder().itemId(GREY_KELTIR_TOOTH).fewer(1).more(1).build(),
            22230, Teeth.builder().itemId(GREY_KELTIR_TOOTH).fewer(1).more(2).build(),
            22231, Teeth.builder().itemId(GREY_KELTIR_TOOTH).fewer(2).more(2).build(),
            22232, Teeth.builder().itemId(BLACK_WOLF_TOOTH).fewer(3).more(3).build(),
            22233, Teeth.builder().itemId(BLACK_WOLF_TOOTH).fewer(3).more(4).build());

    // Rewards
    private static final int[] REWARDS = {
        28, 35, 41, 48, 116,
    };

    // Misc
    private static final int MIN_LEVEL = 3;
    private static final int TEETH_COUNT = 25;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 280).items(GREY_KELTIR_TOOTH, BLACK_WOLF_TOOTH);

        quest.start(BIXON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32175-02.htm")
                .offer("32175-01.htm")
                .accept("32175-03.htm");
        quest.talk(BIXON).atStep(HUNT).run(this::greet);
        quest.link(BIXON, "32175-06.html").atStep(HUNT).run(this::sell);
        quest.link(BIXON, "32175-08.html").atStep(HUNT).open();
        quest.link(BIXON, "32175-09.html").atStep(HUNT).run(this::quit);
        quest.link(BIXON, "32175-11.html").atStep(HUNT).run(this::trade);

        MONSTERS.forEach(
                (monster, teeth) -> quest.kill(monster).atStep(HUNT).byKiller().run(kill -> collect(kill, teeth)));
    }

    private void collect(QuestKill kill, Teeth teeth) {
        final int count = ClockBridge.random().nextBoolean() ? teeth.fewer() : teeth.more();
        items.collect(kill.player(), kill.npc(), teeth.itemId(), count, NO_LIMIT);
    }

    private void greet(QuestTalk talk) {
        final long teeth = items.count(talk.player(), GREY_KELTIR_TOOTH) + items.count(talk.player(), BLACK_WOLF_TOOTH);
        talk.open(teeth > 0 ? "32175-05.html" : "32175-04.html");
    }

    private void sell(QuestClick click) {
        final long teeth =
                items.count(click.player(), GREY_KELTIR_TOOTH) + items.count(click.player(), BLACK_WOLF_TOOTH);
        if (teeth == 0) {
            click.open("32175-07.html");
            return;
        }

        items.rewardAdena(click.player(), 2 * teeth);
        items.takeAll(click.player(), GREY_KELTIR_TOOTH, BLACK_WOLF_TOOTH);
        click.open("32175-06.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32175-09.html");
    }

    private void trade(QuestClick click) {
        final long grey = items.count(click.player(), GREY_KELTIR_TOOTH);
        final long black = items.count(click.player(), BLACK_WOLF_TOOTH);
        if ((grey + black) < TEETH_COUNT) {
            click.open("32175-10.html");
            return;
        }

        // Grey teeth go first, black ones make up the rest.
        final long greyPaid = Math.min(grey, TEETH_COUNT);
        if (greyPaid > 0) {
            items.take(click.player(), GREY_KELTIR_TOOTH, greyPaid);
        }
        if (greyPaid < TEETH_COUNT) {
            items.take(click.player(), BLACK_WOLF_TOOTH, TEETH_COUNT - greyPaid);
        }

        items.reward(click.player(), REWARDS[ClockBridge.random().nextInt(REWARDS.length)], 1);
        click.open("32175-11.html");
    }

    @Builder(toBuilder = true)
    private record Teeth(int itemId, int fewer, int more) {}
}
