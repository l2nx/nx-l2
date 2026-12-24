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
package app.l2nx.highfive.scripts.quests.Q00629_CleanUpTheSwampOfScreams;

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
 * Clean Up The Swamp Of Screams (629)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00629_CleanUpTheSwampOfScreams implements Script {
    // NPC
    private static final int PIERCE = 31553;

    // Items
    private static final int TALON_OF_STAKATO = 7250;
    private static final int GOLDEN_RAM_COIN = 7251;

    // Misc
    private static final int MIN_LEVEL = 66;
    private static final int REQUIRED_TALON_COUNT = 100;
    private static final int COINS = 20;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_TALON = Map.of(
            21508, 0.599, // splinter_stakato
            21509, 0.524, // splinter_stakato_worker
            21510, 0.640, // splinter_stakato_soldier
            21511, 0.830, // splinter_stakato_drone
            21512, 0.970, // splinter_stakato_drone_a
            21513, 0.682, // needle_stakato
            21514, 0.595, // needle_stakato_worker
            21515, 0.727, // needle_stakato_soldier
            21516, 0.879, // needle_stakato_drone
            21517, 0.999); // needle_stakato_drone_a

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 629).items(TALON_OF_STAKATO, GOLDEN_RAM_COIN);

        quest.start(PIERCE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31553-02.htm")
                .offer("31553-01.htm")
                .accept("31553-03.htm");
        quest.talk(PIERCE).atAnyStep().run(this::report);
        quest.link(PIERCE, "31553-04.html", "31553-06.html").atAnyStep().open();
        quest.link(PIERCE, "31553-07.html").atAnyStep().run(this::reward);
        quest.link(PIERCE, "31553-09.html").atAnyStep().run(this::quit);

        CHANCES_OF_A_TALON.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMemberWithKillerLots(2).run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), TALON_OF_STAKATO, 1, NO_LIMIT, chance);
    }

    private void report(QuestTalk talk) {
        talk.open(
                items.count(talk.player(), TALON_OF_STAKATO) >= REQUIRED_TALON_COUNT
                        ? "31553-04.html"
                        : "31553-05.html");
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), TALON_OF_STAKATO) < REQUIRED_TALON_COUNT) {
            click.open("31553-08.html");
            return;
        }

        items.reward(click.player(), GOLDEN_RAM_COIN, COINS);
        items.take(click.player(), TALON_OF_STAKATO, REQUIRED_TALON_COUNT);
        click.open("31553-07.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31553-09.html");
    }
}
