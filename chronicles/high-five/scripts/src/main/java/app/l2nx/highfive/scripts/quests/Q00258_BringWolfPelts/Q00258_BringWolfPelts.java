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
package app.l2nx.highfive.scripts.quests.Q00258_BringWolfPelts;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;

/**
 * Bring Wolf Pelts (258)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00258_BringWolfPelts implements Script {
    // Npc
    private static final int LECTOR = 30001;

    // Item
    private static final int WOLF_PELT = 702;

    // Monsters
    private static final int[] MONSTERS = {
        20120, // Wolf
        20442, // Elder Wolf
    };

    // Rewards: a draw gives the item of the first bound above it
    private static final NavigableMap<Integer, Integer> REWARDS = new TreeMap<>(Map.of(
            1, 390, // Cotton Shirt
            6, 29, // Leather Pants
            9, 22, // Leather Shirt
            13, 1119, // Short Leather Gloves
            16, 426)); // Tunic

    // Misc
    private static final int MIN_LEVEL = 3;
    private static final int WOLF_PELT_COUNT = 40;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 258).items(WOLF_PELT);

        quest.start(LECTOR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30001-01.html")
                .offer("30001-02.htm")
                .accept("30001-03.html");
        quest.talk(LECTOR).atStep(COLLECT).open("30001-04.html");
        quest.talk(LECTOR).atStep(RETURN).run(this::reward);

        quest.kill(MONSTERS).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), WOLF_PELT, 1, WOLF_PELT_COUNT)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), WOLF_PELT) < WOLF_PELT_COUNT) {
            talk.openNothingHere();
            return;
        }

        final int draw = ClockBridge.random().nextInt(REWARDS.lastKey());
        items.give(talk.player(), REWARDS.higherEntry(draw).getValue(), 1);
        talk.progress().finishRepeatable();
        talk.open("30001-05.html");
    }
}
