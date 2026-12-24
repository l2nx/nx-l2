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
package app.l2nx.highfive.scripts.quests.Q00319_ScentOfDeath;

import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Scent of Death (319)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00319_ScentOfDeath implements Script {
    // NPC
    private static final int MINALESS = 30138;

    // Monsters
    private static final int MARSH_ZOMBIE = 20015;
    private static final int MARSH_ZOMBIE_LORD = 20020;

    // Items
    private static final int ZOMBIES_SKIN = 1045;
    private static final int LESSER_HEALING_POTION = 1060;

    // Misc
    private static final int MIN_LEVEL = 11;
    private static final double CHANCE = 0.2;
    private static final int REQUIRED_ITEM_COUNT = 5;
    private static final int ADENA_REWARD = 3350;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 319).items(ZOMBIES_SKIN);

        quest.start(MINALESS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30138-02.htm")
                .offer("30138-03.htm")
                .accept("30138-04.htm");
        quest.talk(MINALESS).atStep(COLLECT).open("30138-05.html");
        quest.talk(MINALESS).atStep(RETURN).run(this::reward);

        quest.kill(MARSH_ZOMBIE, MARSH_ZOMBIE_LORD).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ZOMBIES_SKIN, 1, REQUIRED_ITEM_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        // Not a rated reward: the amounts are paid as written.
        items.give(talk.player(), Inventory.ADENA_ID, ADENA_REWARD);
        items.give(talk.player(), LESSER_HEALING_POTION, 1);
        talk.progress().finishRepeatable();
        talk.open("30138-06.html");
    }
}
