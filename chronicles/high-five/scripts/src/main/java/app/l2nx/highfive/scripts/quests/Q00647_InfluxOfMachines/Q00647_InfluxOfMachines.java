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
package app.l2nx.highfive.scripts.quests.Q00647_InfluxOfMachines;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Influx of Machines (647)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00647_InfluxOfMachines implements Script {
    // NPC
    private static final int GUTENHAGEN = 32069;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_FRAGMENT = Map.ofEntries(
            Map.entry(22801, 0.280), // Cruel Pincer Golem
            Map.entry(22802, 0.227), // Cruel Pincer Golem
            Map.entry(22803, 0.286), // Cruel Pincer Golem
            Map.entry(22804, 0.288), // Horrifying Jackhammer Golem
            Map.entry(22805, 0.235), // Horrifying Jackhammer Golem
            Map.entry(22806, 0.295), // Horrifying Jackhammer Golem
            Map.entry(22807, 0.273), // Scout-type Golem No. 28
            Map.entry(22808, 0.143), // Scout-type Golem No. 2
            Map.entry(22809, 0.629), // Guard Golem
            Map.entry(22810, 0.465), // Micro Scout Golem
            Map.entry(22811, 0.849), // Great Chaos Golem
            Map.entry(22812, 0.463)); // Boom Golem

    // Items
    private static final int BROKEN_GOLEM_FRAGMENT = 15521;
    private static final int[] RECIPES = {
        6881, // Recipe: Forgotten Blade (60%)
        6883, // Recipe: Basalt Battlehammer (60%)
        6885, // Recipe: Imperial Staff (60%)
        6887, // Recipe: Angel Slayer (60%)
        6891, // Recipe: Dragon Hunter Axe (60%)
        6893, // Recipe: Saint Spear (60%)
        6895, // Recipe: Demon Splinter (60%)
        6897, // Recipe: Heavens Divider (60%)
        6899, // Recipe: Arcana Mace (60%)
        7580, // Recipe: Draconic Bow (60%)
    };

    // Misc
    private static final int MIN_LEVEL = 70;
    private static final int FRAGMENT_COUNT = 500;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 647).items(BROKEN_GOLEM_FRAGMENT);

        quest.start(GUTENHAGEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32069-02.htm")
                .offer("32069-01.htm")
                .accept("32069-03.htm");
        quest.talk(GUTENHAGEN).atStep(COLLECT).open("32069-04.html");
        quest.talk(GUTENHAGEN).atStep(RETURN).run(this::report);
        quest.link(GUTENHAGEN, "32069-06.html").atAnyStep().run(this::reward);

        CHANCES_OF_A_FRAGMENT.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BROKEN_GOLEM_FRAGMENT, 1, FRAGMENT_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void report(QuestTalk talk) {
        if (hasTheFragments(talk.player())) {
            talk.open("32069-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        if (!click.progress().isAtStep(RETURN) || !hasTheFragments(click.player())) {
            click.open("32069-07.html");
            return;
        }

        items.give(click.player(), RECIPES[ClockBridge.random().nextInt(RECIPES.length)], 1);
        click.progress().finishRepeatable();
        click.open("32069-06.html");
    }

    private boolean hasTheFragments(Player player) {
        return items.count(player, BROKEN_GOLEM_FRAGMENT) >= FRAGMENT_COUNT;
    }
}
