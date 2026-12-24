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
package app.l2nx.highfive.scripts.quests.Q00303_CollectArrowheads;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Collect Arrowheads (303)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00303_CollectArrowheads implements Script {
    // NPC
    private static final int MINIA = 30029;

    // Item
    private static final int ORCISH_ARROWHEAD = 963;

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int REQUIRED_ITEM_COUNT = 10;

    // Monster
    private static final int TUNATH_ORC_MARKSMAN = 20361;
    private static final double CHANCE = 0.4;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 303).items(ORCISH_ARROWHEAD);

        quest.start(MINIA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30029-02.htm")
                .offer("30029-03.htm")
                .accept("30029-04.htm");
        quest.talk(MINIA).atStep(COLLECT).open("30029-05.html");
        quest.talk(MINIA).atStep(RETURN).run(this::reward);

        quest.kill(TUNATH_ORC_MARKSMAN).atStep(COLLECT).byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ORCISH_ARROWHEAD, 1, REQUIRED_ITEM_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), ORCISH_ARROWHEAD) < REQUIRED_ITEM_COUNT) {
            talk.open("30029-05.html");
            return;
        }

        items.rewardAdena(talk.player(), 1000);
        quests.rewardExperience(talk.player(), 2000, 0);
        talk.progress().finishRepeatable();
        talk.open("30029-06.html");
    }
}
