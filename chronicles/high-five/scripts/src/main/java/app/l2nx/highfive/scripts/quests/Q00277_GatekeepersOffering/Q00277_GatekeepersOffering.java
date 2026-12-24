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
package app.l2nx.highfive.scripts.quests.Q00277_GatekeepersOffering;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Gatekeeper's Offering (277)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00277_GatekeepersOffering implements Script {
    // NPC
    private static final int TAMIL = 30576;

    // Monster
    private static final int GREYSTONE_GOLEM = 20333;

    // Items
    private static final int STARSTONE = 1572;
    private static final int GATEKEEPER_CHARM = 1658;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int STARSTONE_COUNT = 20;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 277).items(STARSTONE);

        quest.start(TAMIL)
                .offer("30576-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30576-01.htm")
                .accept("30576-03.htm");
        quest.talk(TAMIL).atStep(COLLECT).open("30576-04.html");
        quest.talk(TAMIL).atStep(RETURN).run(this::reward);

        quest.kill(GREYSTONE_GOLEM).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), STARSTONE, 1, STARSTONE_COUNT)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), STARSTONE) < STARSTONE_COUNT) {
            talk.open("30576-04.html");
            return;
        }

        items.give(talk.player(), GATEKEEPER_CHARM, 2);
        talk.progress().finishRepeatable();
        talk.open("30576-05.html");
    }
}
