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
package app.l2nx.highfive.scripts.quests.Q00163_LegacyOfThePoet;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Legacy of the Poet (163)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00163_LegacyOfThePoet implements Script {
    // NPC
    private static final int STARDEN = 30220;

    // Monsters
    private static final int BARAQ_ORC_FIGHTER = 20372;
    private static final int BARAQ_ORC_WARRIOR_LEADER = 20373;

    // Items
    private static final int RUMIELS_1ST_POEM = 1038;
    private static final int RUMIELS_2ND_POEM = 1039;
    private static final int RUMIELS_3RD_POEM = 1040;
    private static final int RUMIELS_4TH_POEM = 1041;

    // Misc
    private static final int MIN_LEVEL = 11;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 163).items(RUMIELS_1ST_POEM, RUMIELS_2ND_POEM, RUMIELS_3RD_POEM, RUMIELS_4TH_POEM);

        quest.start(STARDEN)
                .requires(player -> player.getRace() != Race.DARK_ELF, "30220-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30220-01.htm")
                .offer("30220-02.htm")
                .pages("30220-03.html", "30220-04.html")
                .accept("30220-05.htm");
        quest.talk(STARDEN).atAnyStep().run(this::reward);

        quest.kill(BARAQ_ORC_FIGHTER, BARAQ_ORC_WARRIOR_LEADER)
                .atStep(COLLECT)
                .byKiller()
                .run(this::collect);
    }

    private void collect(QuestKill kill) {
        find(kill, RUMIELS_1ST_POEM, 0.1);
        find(kill, RUMIELS_2ND_POEM, 0.2);
        find(kill, RUMIELS_3RD_POEM, 0.2);
        find(kill, RUMIELS_4TH_POEM, 0.4);
        if (hasEveryPoem(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void find(QuestKill kill, int poem, double chance) {
        items.collect(kill.player(), kill.npc(), poem, 1, 1, chance);
    }

    private void reward(QuestTalk talk) {
        if (!hasEveryPoem(talk.player())) {
            talk.open("30220-06.html");
            return;
        }

        quests.rewardExperience(talk.player(), 21643, 943);
        items.rewardAdena(talk.player(), 13890);
        talk.progress().finish();
        talk.open("30220-07.html");
    }

    private boolean hasEveryPoem(Player player) {
        return items.hasAll(player, RUMIELS_1ST_POEM, RUMIELS_2ND_POEM, RUMIELS_3RD_POEM, RUMIELS_4TH_POEM);
    }
}
