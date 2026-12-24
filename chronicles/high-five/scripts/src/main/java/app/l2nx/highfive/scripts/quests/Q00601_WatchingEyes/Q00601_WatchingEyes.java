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
package app.l2nx.highfive.scripts.quests.Q00601_WatchingEyes;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Watching Eyes (601)<br>
 * Original Jython script by disKret.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00601_WatchingEyes implements Script {
    // NPC
    private static final int EYE_OF_ARGOS = 31683;

    // Item
    private static final int PROOF_OF_AVENGER = 7188;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_PROOF = Map.of(
            21306, 0.85,
            21308, 0.79,
            21309, 0.82,
            21310, 0.68,
            21311, 0.63);

    // Misc
    private static final int MIN_LEVEL = 71;
    private static final int PROOFS = 100;

    // Rewards
    private static final int REWARD_ITEM_COUNT = 5;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 601).items(PROOF_OF_AVENGER);

        quest.start(EYE_OF_ARGOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31683-00.htm")
                .offer("31683-01.htm")
                .accept("31683-02.htm");
        quest.talk(EYE_OF_ARGOS).atStep(COLLECT).open("31683-03.html");
        quest.talk(EYE_OF_ARGOS).atStep(RETURN).open("31683-04.html");
        quest.link(EYE_OF_ARGOS, "31683-05.html").atStep(RETURN).run(this::reward);

        CHANCES_OF_A_PROOF.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), PROOF_OF_AVENGER, 1, PROOFS, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), PROOF_OF_AVENGER) < PROOFS) {
            click.open("31683-06.html");
            return;
        }

        switch (ClockBridge.random().nextInt(4)) {
            case 0 -> rewardWithItem(click, 6699, 90000);
            case 1 -> rewardWithItem(click, 6698, 80000);
            case 2 -> rewardWithItem(click, 6700, 40000);
            default -> items.rewardAdena(click.player(), 230000);
        }
        click.progress().finishRepeatable();
        click.open("31683-05.html");
    }

    private void rewardWithItem(QuestClick click, int itemId, long adena) {
        items.give(click.player(), itemId, REWARD_ITEM_COUNT);
        quests.rewardExperience(click.player(), 120000, 10000);
        items.rewardAdena(click.player(), adena);
    }
}
