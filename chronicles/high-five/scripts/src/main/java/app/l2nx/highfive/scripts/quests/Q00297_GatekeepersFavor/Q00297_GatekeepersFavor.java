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
package app.l2nx.highfive.scripts.quests.Q00297_GatekeepersFavor;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Gatekeeper's Favor (297)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00297_GatekeepersFavor implements Script {
    // NPC
    private static final int WIRPHY = 30540;

    // Monster
    private static final int WHINSTONE_GOLEM = 20521;

    // Items
    private static final int STARSTONE = 1573;
    private static final int GATEKEEPER_TOKEN = 1659;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int REQUIRED_STONES = 20;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 297).items(STARSTONE);

        quest.start(WIRPHY)
                .offer("30540-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30540-01.htm")
                .accept("30540-03.htm");
        quest.talk(WIRPHY).atStep(COLLECT).open("30540-04.html");
        quest.talk(WIRPHY).atStep(RETURN).run(this::reward);

        // At RETURN too: a player short of stones there could not finish otherwise.
        quest.kill(WHINSTONE_GOLEM).atStep(COLLECT, RETURN).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), STARSTONE, 1, REQUIRED_STONES)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), STARSTONE) < REQUIRED_STONES) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), GATEKEEPER_TOKEN, 2);
        talk.progress().finishRepeatable();
        talk.open("30540-05.html");
    }
}
