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
package app.l2nx.highfive.scripts.quests.Q00341_HuntingForWildBeasts;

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
 * Hunting for Wild Beasts (341)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00341_HuntingForWildBeasts implements Script {
    // NPC
    private static final int PANO = 30078;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SKIN = Map.of(
            20203, 0.99,
            20310, 0.87,
            20021, 0.83,
            20335, 0.87);

    // Item
    private static final int BEAR_SKIN = 4259;

    // Misc
    private static final int MIN_LEVEL = 20;
    private static final int ADENA_COUNT = 3710;
    private static final int REQUIRED_COUNT = 20;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 341).items(BEAR_SKIN);

        quest.start(PANO)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30078-02.htm")
                .offer("30078-01.html")
                .pages("30078-03.htm")
                .accept("30078-04.htm");
        quest.talk(PANO).atStep(COLLECT).open("30078-06.html");
        quest.talk(PANO).atStep(RETURN).run(this::reward);

        CHANCES_OF_A_SKIN.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BEAR_SKIN, 1, REQUIRED_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), BEAR_SKIN) < REQUIRED_COUNT) {
            talk.open("30078-06.html");
            return;
        }

        items.rewardAdena(talk.player(), ADENA_COUNT);
        talk.progress().finishRepeatable();
        talk.open("30078-05.html");
    }
}
