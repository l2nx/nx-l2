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
package app.l2nx.highfive.scripts.quests.Q00165_ShilensHunt;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
 * Shilen's Hunt (165)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00165_ShilensHunt implements Script {
    // NPC
    private static final int NELSYA = 30348;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_BEZOAR = Map.of(
            20456, 1.0, // Ashen Wolf
            20529, 1.0 / 3, // Young Brown Keltir
            20532, 1.0 / 3, // Brown Keltir
            20536, 2.0 / 3); // Elder Brown Keltir

    // Items
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int DARK_BEZOAR = 1160;

    // Misc
    private static final int MIN_LEVEL = 3;
    private static final int REQUIRED_COUNT = 13;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 165).items(DARK_BEZOAR);

        quest.start(NELSYA)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30348-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30348-01.htm")
                .offer("30348-02.htm")
                .accept("30348-03.htm");
        quest.talk(NELSYA).atStep(COLLECT).open("30348-04.html");
        quest.talk(NELSYA).atStep(RETURN).run(this::reward);

        CHANCES_OF_A_BEZOAR.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), DARK_BEZOAR, 1, REQUIRED_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), DARK_BEZOAR) < REQUIRED_COUNT) {
            talk.open("30348-04.html");
            return;
        }

        items.give(talk.player(), LESSER_HEALING_POTION, 5);
        quests.rewardExperience(talk.player(), 1000, 0);
        talk.progress().finish();
        talk.open("30348-05.html");
    }
}
