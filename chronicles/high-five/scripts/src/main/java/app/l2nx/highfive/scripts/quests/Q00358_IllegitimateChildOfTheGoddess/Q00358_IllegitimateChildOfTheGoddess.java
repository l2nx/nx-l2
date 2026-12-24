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
package app.l2nx.highfive.scripts.quests.Q00358_IllegitimateChildOfTheGoddess;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Illegitimate Child of the Goddess (358)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00358_IllegitimateChildOfTheGoddess implements Script {
    // NPC
    private static final int OLTRAN = 30862;

    // Item
    private static final int SNAKE_SCALE = 5868;

    // Misc
    private static final int MIN_LEVEL = 63;
    private static final int SNAKE_SCALE_COUNT = 108;

    // Rewards
    private static final int[] REWARDS = {
        5364, // Recipe: Sealed Dark Crystal Shield(60%)
        5366, // Recipe: Sealed Shield of Nightmare(60%)
        6329, // Recipe: Sealed Phoenix Necklace(70%)
        6331, // Recipe: Sealed Phoenix Earring(70%)
        6333, // Recipe: Sealed Phoenix Ring(70%)
        6335, // Recipe: Sealed Majestic Necklace(70%)
        6337, // Recipe: Sealed Majestic Earring(70%)
        6339, // Recipe: Sealed Majestic Ring(70%)
    };

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SCALE = Map.of(
            20672, 0.71, // trives
            20673, 0.74); // falibati

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 358).items(SNAKE_SCALE);

        quest.start(OLTRAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30862-05.html")
                .offer("30862-01.htm")
                .pages("30862-02.htm", "30862-03.htm")
                .accept("30862-04.htm");
        quest.talk(OLTRAN).atStep(COLLECT, RETURN).run(this::reward);

        CHANCES_OF_A_SCALE.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), SNAKE_SCALE, 1, SNAKE_SCALE_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), SNAKE_SCALE) < SNAKE_SCALE_COUNT) {
            talk.open("30862-06.html");
            return;
        }

        items.reward(talk.player(), REWARDS[ClockBridge.random().nextInt(REWARDS.length)], 1);
        talk.progress().finishRepeatable();
        talk.open("30862-07.html");
    }
}
