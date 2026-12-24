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
package app.l2nx.highfive.scripts.quests.Q00157_RecoverSmuggledGoods;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Recover Smuggled Goods (157)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00157_RecoverSmuggledGoods implements Script {
    // NPC
    private static final int WILFORD = 30005;

    // Monster
    private static final int GIANT_TOAD = 20121;

    // Items
    private static final int BUCKLER = 20;
    private static final int ADAMANTITE_ORE = 1024;

    // Misc
    private static final int MIN_LEVEL = 5;
    private static final int REQUIRED_ORE = 20;
    private static final double CHANCE = 0.4;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 157).items(ADAMANTITE_ORE);

        quest.start(WILFORD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30005-01.htm")
                .offer("30005-02.htm")
                .pages("30005-03.htm")
                .accept("30005-04.htm");
        quest.talk(WILFORD).atStep(COLLECT).open("30005-05.html");
        quest.talk(WILFORD).atStep(RETURN).run(this::reward);

        quest.kill(GIANT_TOAD).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ADAMANTITE_ORE, 1, REQUIRED_ORE, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), ADAMANTITE_ORE) < REQUIRED_ORE) {
            talk.open("30005-05.html");
            return;
        }

        items.give(talk.player(), BUCKLER, 1);
        talk.progress().finish();
        talk.open("30005-06.html");
    }
}
