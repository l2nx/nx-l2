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
package app.l2nx.highfive.scripts.quests.Q00360_PlunderTheirSupplies;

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
 * Plunder Supplies (360)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00360_PlunderTheirSupplies implements Script {
    // NPC
    private static final int COLEMAN = 30873;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_SUPPLIES = Map.of(
            20666, 0.50, // Taik Orc Seeker
            20669, 0.75); // Taik Orc Supply Leader

    // Items
    private static final int RECIPE_OF_SUPPLY = 5870;
    private static final int SUSPICIOUS_DOCUMENT_PIECE = 5871;
    private static final int SUPPLY_ITEMS = 5872;

    // Misc
    private static final int MIN_LEVEL = 52;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE_OF_A_DOCUMENT = 0.1;
    /** The next piece after these makes the recipe with them. */
    private static final int PIECES = 4;

    private static final long ADENA_PER_SUPPLY = 100;
    private static final long ADENA_FOR_SUPPLIES = 6000;
    private static final long ADENA_PER_RECIPE = 6000;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 360).items(SUPPLY_ITEMS, SUSPICIOUS_DOCUMENT_PIECE, RECIPE_OF_SUPPLY);

        quest.start(COLEMAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30873-01.html")
                .offer("30873-02.htm")
                .pages("30873-03.htm")
                .accept("30873-04.htm");
        quest.talk(COLEMAN).atAnyStep().run(this::reward);
        quest.link(COLEMAN, "30873-09.html").atAnyStep().open();
        quest.link(COLEMAN, "30873-10.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30873-10.html");
        });

        CHANCES_OF_SUPPLIES.forEach(
                (monster, chance) -> quest.kill(monster).atAnyStep().byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chanceOfSupplies) {
        items.collect(kill.player(), kill.npc(), SUPPLY_ITEMS, 1, NO_LIMIT, chanceOfSupplies);

        if (items.count(kill.player(), SUSPICIOUS_DOCUMENT_PIECE) < PIECES) {
            items.collect(kill.player(), kill.npc(), SUSPICIOUS_DOCUMENT_PIECE, 1, NO_LIMIT, CHANCE_OF_A_DOCUMENT);
        } else if (items.collect(kill.player(), kill.npc(), RECIPE_OF_SUPPLY, 1, NO_LIMIT, CHANCE_OF_A_DOCUMENT)) {
            items.takeAll(kill.player(), SUSPICIOUS_DOCUMENT_PIECE);
        }
    }

    private void reward(QuestTalk talk) {
        final long supplies = items.count(talk.player(), SUPPLY_ITEMS);
        final long recipes = items.count(talk.player(), RECIPE_OF_SUPPLY);
        if ((supplies == 0) && (recipes == 0)) {
            talk.open("30873-05.html");
            return;
        }

        final long forSupplies = supplies == 0 ? 0 : (supplies * ADENA_PER_SUPPLY) + ADENA_FOR_SUPPLIES;
        items.rewardAdena(talk.player(), forSupplies + (recipes * ADENA_PER_RECIPE));
        items.takeAll(talk.player(), SUPPLY_ITEMS, RECIPE_OF_SUPPLY);
        if (supplies == 0) {
            talk.open("30873-08.html");
        } else {
            talk.open(recipes == 0 ? "30873-06.html" : "30873-07.html");
        }
    }
}
