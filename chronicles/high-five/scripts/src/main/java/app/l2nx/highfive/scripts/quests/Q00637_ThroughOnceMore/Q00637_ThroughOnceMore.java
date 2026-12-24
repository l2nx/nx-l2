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
package app.l2nx.highfive.scripts.quests.Q00637_ThroughOnceMore;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Through the Gate Once More (637)<br>
 * Original Jython script by BiTi! and DrLecter.
 * @author DS
 */
@RequiredArgsConstructor
public final class Q00637_ThroughOnceMore implements Script {
    // NPC
    private static final int FLAURON = 32010;

    // Monsters
    private static final int[] MOBS = {21565, 21566, 21567};

    // Items
    private static final int VISITOR_MARK = 8064;
    private static final int FADED_MARK = 8065;
    private static final int NECRO_HEART = 8066;
    private static final int PAGANS_MARK = 8067;
    private static final int ANTEROOM_KEY = 8273;

    // Misc
    private static final int MIN_LEVEL = 73;
    private static final int REQUIRED_HEART_COUNT = 10;
    private static final double CHANCE = 0.9;

    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 637).items(NECRO_HEART);

        // Only the Faded Visitor's Mark opens the quest; the other pages say why the player has no business here.
        quest.start(FLAURON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32010-01.htm")
                .requires(player -> items.has(player, FADED_MARK) || !items.has(player, VISITOR_MARK), "32010-01a.htm")
                .requires(player -> items.has(player, FADED_MARK) || !items.has(player, PAGANS_MARK), "32010-0.htm")
                .requires(player -> items.has(player, FADED_MARK), "32010-01.htm")
                .offer("32010-02.htm")
                .pages("32010-06.htm", "32010-07.htm", "32010-08.htm", "32010-09.htm", "32010-10.htm")
                .accept("32010-03.htm");
        quest.talk(FLAURON).atAnyStep().run(this::report);

        quest.kill(MOBS).atAnyStep().byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), NECRO_HEART, 1, REQUIRED_HEART_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void report(QuestTalk talk) {
        if (!talk.progress().isAtStep(RETURN) || (items.count(talk.player(), NECRO_HEART) < REQUIRED_HEART_COUNT)) {
            talk.open("32010-04.htm");
            return;
        }

        items.take(talk.player(), NECRO_HEART, REQUIRED_HEART_COUNT);
        items.take(talk.player(), FADED_MARK, 1);
        items.give(talk.player(), PAGANS_MARK, 1);
        items.give(talk.player(), ANTEROOM_KEY, 10);
        talk.progress().finishRepeatable();
        talk.open("32010-05.htm");
    }
}
