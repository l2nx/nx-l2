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
package app.l2nx.highfive.scripts.quests.Q00264_KeenClaws;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestKill;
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
 * Keen Claws (264)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00264_KeenClaws implements Script {
    // Npc
    private static final int PAINT = 30136;

    // Item
    private static final int WOLF_CLAW = 1367;

    // Monsters
    private static final Map<Integer, Claws> MONSTERS = Map.of(
            20003, Claws.builder().chance(0.5).fewer(2).more(8).shareOfMore(0.5).build(), // Goblin
            20456, Claws.builder().chance(1).fewer(1).more(2).shareOfMore(0.2).build()); // Ashen Wolf

    // Rewards: a draw gives the items of the first bound above it
    private static final NavigableMap<Integer, List<ItemHolder>> REWARDS = new TreeMap<>(Map.of(
            1, List.of(Items.item(4633, 1)),
            2, List.of(Items.adena(2000)),
            5, List.of(Items.item(5140, 1)),
            8, List.of(Items.item(735, 1), Items.adena(50)),
            11, List.of(Items.item(737, 1)),
            14, List.of(Items.item(734, 1)),
            17, List.of(Items.item(35, 1), Items.adena(50))));

    // Misc
    private static final int MIN_LEVEL = 3;
    private static final int WOLF_CLAW_COUNT = 50;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 264).items(WOLF_CLAW);

        quest.start(PAINT)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30136-01.htm")
                .offer("30136-02.htm")
                .accept("30136-03.htm");
        quest.talk(PAINT).atStep(COLLECT).open("30136-04.html");
        quest.talk(PAINT).atStep(RETURN).run(this::reward);

        MONSTERS.forEach((monster, claws) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, claws)));
    }

    private void collect(QuestKill kill, Claws claws) {
        final int count = ClockBridge.random().nextDouble() < claws.shareOfMore() ? claws.more() : claws.fewer();
        if (items.collect(kill.player(), kill.npc(), WOLF_CLAW, count, WOLF_CLAW_COUNT, claws.chance())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), WOLF_CLAW) < WOLF_CLAW_COUNT) {
            talk.openNothingHere();
            return;
        }

        final int draw = ClockBridge.random().nextInt(REWARDS.lastKey());
        for (ItemHolder item : REWARDS.higherEntry(draw).getValue()) {
            items.reward(talk.player(), item.getId(), item.getCount());
        }
        if (draw == 0) {
            talk.player().tell(new SoundPlayed("ItemSound.quest_jackpot"));
        }
        talk.progress().finishRepeatable();
        talk.open("30136-05.html");
    }

    @Builder(toBuilder = true)
    private record Claws(double chance, int fewer, int more, double shareOfMore) {}
}
