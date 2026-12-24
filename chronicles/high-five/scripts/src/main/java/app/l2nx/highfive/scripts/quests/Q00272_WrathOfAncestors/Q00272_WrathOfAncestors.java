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
package app.l2nx.highfive.scripts.quests.Q00272_WrathOfAncestors;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Wrath of Ancestors (272)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00272_WrathOfAncestors implements Script {
    // NPC
    private static final int LIVINA = 30572;

    // Items
    private static final int GRAVE_ROBBERS_HEAD = 1474;

    // Monsters
    private static final int[] MONSTERS = {
        20319, // Goblin Grave Robber
        20320, // Goblin Tomb Raider Leader
    };

    // Misc
    private static final int MIN_LEVEL = 5;
    private static final int REQUIRED_HEADS = 50;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 272).items(GRAVE_ROBBERS_HEAD);

        quest.start(LIVINA)
                .requires(player -> player.getRace() == Race.ORC, "30572-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30572-02.htm")
                .offer("30572-03.htm")
                .accept("30572-04.htm");
        quest.talk(LIVINA).atStep(COLLECT).open("30572-05.html");
        quest.talk(LIVINA).atStep(RETURN).run(this::reward);

        quest.kill(MONSTERS).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GRAVE_ROBBERS_HEAD, 1, REQUIRED_HEADS)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 1500);
        talk.progress().finishRepeatable();
        talk.open("30572-06.html");
    }
}
