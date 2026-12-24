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
package app.l2nx.highfive.scripts.quests.Q00354_ConquestOfAlligatorIsland;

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
import lombok.RequiredArgsConstructor;

/**
 * Conquest of Alligator Island (354)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00354_ConquestOfAlligatorIsland implements Script {
    // NPC
    private static final int KLUCK = 30895;

    // Items
    private static final int ALLIGATOR_TOOTH = 5863;
    private static final int MYSTERIOUS_MAP_PIECE = 5864;
    private static final int PIRATES_TREASURE_MAP = 5915;

    // Misc
    private static final int MIN_LEVEL = 38;
    private static final int TOOTH_ADENA = 220;
    private static final int SMALL_BONUS = 3100;
    private static final int BIG_BONUS = 10700;
    private static final int TEETH_FOR_BIG_BONUS = 100;
    private static final int MAP_PIECES = 10;
    private static final double MAP_PIECE_CHANCE = 0.1;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_TOOTH = Map.of(
            20804, 0.84, // Crokian Lad
            20805, 0.91, // Dailaon Lad
            20806, 0.88, // Crokian Lad Warrior
            20807, 0.92); // Farhite Lad
    private static final Map<Integer, Integer> PERCENT_OF_TWO_TEETH = Map.of(
            20808, 14, // Nos Lad
            20991, 69); // Swamp Tribe

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 354).items(ALLIGATOR_TOOTH, MYSTERIOUS_MAP_PIECE);

        quest.start(KLUCK)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30895-03.html")
                .offer("30895-01.htm")
                .accept("30895-02.html");
        quest.talk(KLUCK).atAnyStep().run(this::greet);
        quest.link(KLUCK, "30895-04.html", "30895-05.html", "30895-09.html")
                .atAnyStep()
                .open();
        quest.link(KLUCK, "ADENA").atAnyStep().run(this::payForTeeth);
        quest.link(KLUCK, "REWARD").atAnyStep().run(this::assembleMap);
        quest.link(KLUCK, "30895-10.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30895-10.html");
        });

        CHANCES_OF_A_TOOTH.forEach((monster, chance) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> {
                    items.collect(kill.player(), kill.npc(), ALLIGATOR_TOOTH, 1, NO_LIMIT, chance);
                    findMapPiece(kill);
                }));
        PERCENT_OF_TWO_TEETH.forEach((monster, percent) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> {
                    final int teeth = ClockBridge.random().nextInt(100) < percent ? 2 : 1;
                    items.collect(kill.player(), kill.npc(), ALLIGATOR_TOOTH, teeth, NO_LIMIT);
                    findMapPiece(kill);
                }));
    }

    private void findMapPiece(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), MYSTERIOUS_MAP_PIECE, 1, 1, NO_LIMIT, MAP_PIECE_CHANCE, false);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.has(talk.player(), MYSTERIOUS_MAP_PIECE) ? "30895-11.html" : "30895-04.html");
    }

    private void payForTeeth(QuestClick click) {
        final long teeth = items.count(click.player(), ALLIGATOR_TOOTH);
        if (teeth == 0) {
            click.open("30895-08.html");
            return;
        }

        final boolean many = teeth >= TEETH_FOR_BIG_BONUS;
        items.rewardAdena(click.player(), (teeth * TOOTH_ADENA) + (many ? BIG_BONUS : SMALL_BONUS));
        items.takeAll(click.player(), ALLIGATOR_TOOTH);
        click.open(many ? "30895-06.html" : "30895-07.html");
    }

    private void assembleMap(QuestClick click) {
        final long pieces = items.count(click.player(), MYSTERIOUS_MAP_PIECE);
        if (pieces >= MAP_PIECES) {
            items.give(click.player(), PIRATES_TREASURE_MAP, 1);
            items.take(click.player(), MYSTERIOUS_MAP_PIECE, MAP_PIECES);
            click.open("30895-13.html");
        } else if (pieces > 0) {
            click.open("30895-12.html");
        }
    }
}
