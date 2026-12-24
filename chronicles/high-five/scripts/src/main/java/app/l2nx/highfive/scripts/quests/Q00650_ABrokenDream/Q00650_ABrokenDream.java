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
package app.l2nx.highfive.scripts.quests.Q00650_ABrokenDream;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00117_TheOceanOfDistantStars.Q00117_TheOceanOfDistantStars;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * A Broken Dream (650)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00650_ABrokenDream implements Script {
    // NPC
    private static final int GHOST_OF_A_RAILROAD_ENGINEER = 32054;

    // Item
    private static final int REMNANTS_OF_OLD_DWARVES_DREAMS = 8514;

    // Misc
    private static final int MIN_LEVEL = 39;

    // Monsters
    private static final int NO_LIMIT = 0;
    private static final Map<Integer, Double> CHANCES_OF_A_REMNANT = Map.of(
            22027, 0.575, // Forgotten Crewman
            22028, 0.515); // Vagabond of the Ruins

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 650).items(REMNANTS_OF_OLD_DWARVES_DREAMS);

        quest.start(GHOST_OF_A_RAILROAD_ENGINEER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32054-02.htm")
                .requires(
                        player -> quests.of(player, Q00117_TheOceanOfDistantStars.class)
                                .isCompleted(),
                        "32054-04.htm")
                .offer("32054-01.htm")
                .accept("32054-03.htm");
        quest.talk(GHOST_OF_A_RAILROAD_ENGINEER).atStep(COLLECT).run(this::greet);
        quest.link(GHOST_OF_A_RAILROAD_ENGINEER, "32054-07.html", "32054-08.html")
                .atStep(COLLECT)
                .open();
        quest.link(GHOST_OF_A_RAILROAD_ENGINEER, "32054-09.html")
                .atStep(COLLECT)
                .run(click -> {
                    click.progress().finishRepeatable();
                    click.open("32054-09.html");
                });

        CHANCES_OF_A_REMNANT.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void greet(QuestTalk talk) {
        talk.open(items.has(talk.player(), REMNANTS_OF_OLD_DWARVES_DREAMS) ? "32054-05.html" : "32054-06.html");
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), REMNANTS_OF_OLD_DWARVES_DREAMS, 1, NO_LIMIT, chance);
    }
}
