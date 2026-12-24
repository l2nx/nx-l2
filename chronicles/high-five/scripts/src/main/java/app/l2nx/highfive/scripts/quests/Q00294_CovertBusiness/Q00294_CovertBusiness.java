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
package app.l2nx.highfive.scripts.quests.Q00294_CovertBusiness;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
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
 * Covert Business (294)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00294_CovertBusiness implements Script {
    // NPC
    private static final int KEEF = 30534;

    // Monsters: a kill brings one fang, and one more for each of these numbers that its roll of 0 to 9 does not exceed.
    private static final Map<Integer, List<Integer>> ROLLS_FOR_MORE_FANGS = Map.of(
            20370, List.of(6, 3, 1),
            20480, List.of(5, 2));

    // Item
    private static final int BAT_FANG = 1491;

    // Reward
    private static final int RING_OF_RACCOON = 1508;

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int REQUIRED_ITEM_COUNT = 100;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 294).items(BAT_FANG);

        quest.start(KEEF)
                .requires(player -> player.getRace() == Race.DWARF, "30534-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30534-01.htm")
                .offer("30534-02.htm")
                .accept("30534-03.htm");
        quest.talk(KEEF).atStep(COLLECT).open("30534-04.html");
        quest.talk(KEEF).atStep(RETURN).run(this::reward);

        ROLLS_FOR_MORE_FANGS.forEach((monster, rolls) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, rolls)));
    }

    private void collect(QuestKill kill, List<Integer> rollsForMore) {
        final int roll = ClockBridge.random().nextInt(10);
        final int fangs =
                1 + (int) rollsForMore.stream().filter(most -> roll <= most).count();
        if (items.collect(kill.player(), kill.npc(), BAT_FANG, fangs, REQUIRED_ITEM_COUNT)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        final String page;
        if (items.has(talk.player(), RING_OF_RACCOON)) {
            items.rewardAdena(talk.player(), 2400);
            page = "30534-06.html";
        } else {
            items.give(talk.player(), RING_OF_RACCOON, 1);
            page = "30534-05.html";
        }

        quests.rewardExperience(talk.player(), 0, 600);
        talk.progress().finishRepeatable();
        talk.open(page);
    }
}
