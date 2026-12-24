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
package app.l2nx.highfive.scripts.quests.Q00324_SweetestVenom;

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
 * Sweetest Venom (324)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00324_SweetestVenom implements Script {
    // NPC
    private static final int ASTARON = 30351;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            20034, 0.26, // Prowler
            20038, 0.29, // Venomous Spider
            20043, 0.3); // Arachnid Tracker

    // Items
    private static final int VENOM_SAC = 1077;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int REQUIRED_SACS = 10;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 324).items(VENOM_SAC);

        quest.start(ASTARON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30351-02.html")
                .offer("30351-03.htm")
                .accept("30351-04.htm");
        quest.talk(ASTARON).atStep(COLLECT).open("30351-05.html");
        quest.talk(ASTARON).atStep(RETURN).run(this::reward);

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), VENOM_SAC, 1, REQUIRED_SACS, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 5810);
        talk.progress().finishRepeatable();
        talk.open("30351-06.html");
    }
}
