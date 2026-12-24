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
package app.l2nx.highfive.scripts.quests.Q00269_InventionAmbition;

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
 * Invention Ambition (269)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00269_InventionAmbition implements Script {
    // NPC
    private static final int INVENTOR_MARU = 32486;

    // Item
    private static final int ENERGY_ORE = 10866;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            21124, 0.46, // Red Eye Barbed Bat
            21125, 0.48, // Northern Trimden
            21126, 0.5, // Kerope Werewolf
            21127, 0.64, // Northern Goblin
            21128, 0.66, // Spine Golem
            21129, 0.68, // Kerope Werewolf Chief
            21130, 0.76, // Northern Goblin Leader
            21131, 0.78); // Enchanted Spine Golem

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 269).items(ENERGY_ORE);

        quest.start(INVENTOR_MARU)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32486-02.html")
                .offer("32486-01.htm")
                .pages("32486-03.htm")
                .accept("32486-04.htm");
        quest.talk(INVENTOR_MARU).atAnyStep().run(this::reward);
        quest.link(INVENTOR_MARU, "32486-07.html").atAnyStep().run(this::quit);
        quest.link(INVENTOR_MARU, "32486-08.html").atAnyStep().open();

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), ENERGY_ORE, 1, NO_LIMIT, chance);
    }

    private void reward(QuestTalk talk) {
        final long count = items.count(talk.player(), ENERGY_ORE);
        if (count == 0) {
            talk.open("32486-05.html");
            return;
        }

        items.rewardAdena(talk.player(), (count * 50) + (count >= 10 ? 2044 : 0));
        items.takeAll(talk.player(), ENERGY_ORE);
        talk.open("32486-06.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32486-07.html");
    }
}
