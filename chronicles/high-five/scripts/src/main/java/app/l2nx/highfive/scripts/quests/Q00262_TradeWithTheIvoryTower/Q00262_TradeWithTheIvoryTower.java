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
package app.l2nx.highfive.scripts.quests.Q00262_TradeWithTheIvoryTower;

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
 * Trade With The Ivory Tower (262)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00262_TradeWithTheIvoryTower implements Script {
    // NPC
    private static final int VOLLODOS = 30137;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SAC = Map.of(
            20007, 0.3, // Green Fungus
            20400, 0.4); // Blood Fungus

    // Item
    private static final int SPORE_SAC = 707;

    // Misc
    private static final int MIN_LEVEL = 8;
    private static final int REQUIRED_ITEM_COUNT = 10;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 262).items(SPORE_SAC);

        quest.start(VOLLODOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30137-01.htm")
                .offer("30137-02.htm")
                .accept("30137-03.htm");
        quest.talk(VOLLODOS).atStep(COLLECT).run(this::remind);
        quest.talk(VOLLODOS).atStep(RETURN).run(this::reward);

        CHANCES_OF_A_SAC.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), SPORE_SAC, 1, REQUIRED_ITEM_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void remind(QuestTalk talk) {
        if (items.count(talk.player(), SPORE_SAC) < REQUIRED_ITEM_COUNT) {
            talk.open("30137-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), SPORE_SAC) < REQUIRED_ITEM_COUNT) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 3000);
        talk.progress().finishRepeatable();
        talk.open("30137-05.html");
    }
}
