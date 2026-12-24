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
package app.l2nx.highfive.scripts.quests.Q00313_CollectSpores;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Collect Spores (313)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00313_CollectSpores implements Script {
    // NPC
    private static final int HERBIEL = 30150;

    // Monster
    private static final int SPORE_FUNGUS = 20509;
    private static final double CHANCE = 0.4;

    // Item
    private static final int SPORE_SAC = 1118;

    // Misc
    private static final int MIN_LEVEL = 8;
    private static final int REQUIRED_SAC_COUNT = 10;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 313).items(SPORE_SAC);

        quest.start(HERBIEL)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30150-02.htm")
                .offer("30150-03.htm")
                .pages("30150-04.htm")
                .accept("30150-05.htm");
        quest.talk(HERBIEL).atStep(COLLECT).run(this::remind);
        quest.talk(HERBIEL).atStep(RETURN).run(this::reward);

        quest.kill(SPORE_FUNGUS).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), SPORE_SAC, 1, REQUIRED_SAC_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void remind(QuestTalk talk) {
        if (items.count(talk.player(), SPORE_SAC) < REQUIRED_SAC_COUNT) {
            talk.open("30150-06.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), SPORE_SAC) < REQUIRED_SAC_COUNT) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 3500);
        talk.progress().finishRepeatable();
        talk.open("30150-07.html");
    }
}
