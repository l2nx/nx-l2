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
package app.l2nx.highfive.scripts.quests.Q00266_PleasOfPixies;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
 * Pleas of Pixies (266)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00266_PleasOfPixies implements Script {
    // NPC
    private static final int PIXY_MURIKA = 31852;

    // Items
    private static final int PREDATORS_FANG = 1334;

    // Monsters
    private static final Map<Integer, Fangs> MONSTERS = Map.of(
            20537, Fangs.builder().chance(1).fewer(2).more(2).build(), // Elder Red Keltir
            20525, Fangs.builder().chance(1).fewer(2).more(3).build(), // Gray Wolf
            20534, Fangs.builder().chance(0.6).fewer(1).more(1).build(), // Red Keltir
            20530, Fangs.builder().chance(0.8).fewer(1).more(1).build()); // Young Red Keltir

    // Rewards: a draw of 100 gives the items of the first bound above it
    private static final int JACKPOT_BOUND = 2;
    private static final NavigableMap<Integer, List<ItemHolder>> REWARDS = new TreeMap<>(Map.of(
            JACKPOT_BOUND,
            List.of(Items.item(1337, 1), Items.item(3032, 1)), // Emerald, Recipe: Spiritshot D
            20,
            List.of(Items.item(2176, 1), Items.item(1338, 1)), // Recipe: Leather Boots, Blue Onyx
            45,
            List.of(Items.item(1339, 1), Items.item(1061, 1)), // Onyx, Greater Healing Potion
            100,
            List.of(Items.item(1336, 1), Items.item(1060, 1)))); // Glass Shard, Lesser Healing Potion

    // Misc
    private static final int MIN_LEVEL = 3;
    private static final int FANG_COUNT = 100;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 266).items(PREDATORS_FANG);

        quest.start(PIXY_MURIKA)
                .requires(player -> player.getRace() == Race.ELF, "31852-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31852-02.htm")
                .offer("31852-03.htm")
                .accept("31852-04.htm");
        quest.talk(PIXY_MURIKA).atStep(COLLECT).open("31852-05.html");
        quest.talk(PIXY_MURIKA).atStep(RETURN).run(this::reward);

        MONSTERS.forEach((monster, fangs) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, fangs)));
    }

    private void collect(QuestKill kill, Fangs fangs) {
        final int count = ClockBridge.random().nextBoolean() ? fangs.fewer() : fangs.more();
        if (items.collect(kill.player(), kill.npc(), PREDATORS_FANG, count, FANG_COUNT, fangs.chance())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), PREDATORS_FANG) < FANG_COUNT) {
            talk.openNothingHere();
            return;
        }

        final int draw = ClockBridge.random().nextInt(REWARDS.lastKey());
        if (draw < JACKPOT_BOUND) {
            talk.player().tell(new SoundPlayed("ItemSound.quest_jackpot"));
        }
        for (ItemHolder item : REWARDS.higherEntry(draw).getValue()) {
            items.reward(talk.player(), item.getId(), item.getCount());
        }
        talk.progress().finishRepeatable();
        talk.open("31852-06.html");
    }

    @Builder(toBuilder = true)
    private record Fangs(double chance, int fewer, int more) {}
}
