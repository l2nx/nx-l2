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
package app.l2nx.highfive.scripts.quests.Q00432_BirthdayPartySong;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Birthday Party Song (432)<br>
 * Original Jython script by CubicVirtuoso.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00432_BirthdayPartySong implements Script {
    // NPC
    private static final int OCTAVIA = 31043;

    // Monster
    private static final int GOLEM = 21103;

    // Item
    private static final int RED_CRYSTAL = 7541;

    // Reward
    private static final int ECHO_CRYSTAL = 7061;

    // Misc
    private static final int MIN_LEVEL = 31;
    private static final int REQUIRED_ITEM_COUNT = 50;
    private static final double CHANCE = 0.5;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 432).items(RED_CRYSTAL);

        quest.start(OCTAVIA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31043-00.htm")
                .offer("31043-01.htm")
                .accept("31043-02.htm");
        quest.talk(OCTAVIA).atStep(COLLECT).open("31043-03.html");
        quest.talk(OCTAVIA).atStep(RETURN).open("31043-04.html");
        quest.link(OCTAVIA, "31043-05.html").atAnyStep().run(this::reward);

        quest.kill(GOLEM).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), RED_CRYSTAL, 1, REQUIRED_ITEM_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), RED_CRYSTAL) < REQUIRED_ITEM_COUNT) {
            click.open("31043-06.html");
            return;
        }

        items.give(click.player(), ECHO_CRYSTAL, 25);
        click.progress().finishRepeatable();
        click.open("31043-05.html");
    }
}
