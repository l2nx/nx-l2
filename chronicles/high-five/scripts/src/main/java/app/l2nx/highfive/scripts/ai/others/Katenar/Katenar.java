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
package app.l2nx.highfive.scripts.ai.others.Katenar;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.scripts.quests.Q00065_CertifiedSoulBreaker.Q00065_CertifiedSoulBreaker;

/**
 * Katenar AI for quests Certified Soul Breaker (65)
 * @author ivantotov
 */
public class Katenar extends Script {
    // NPC
    private static final int KATENAR = 32242;

    // Item
    private static final int SEALED_DOCUMENT = 9803;

    // Steps of Q00065
    private static final int SEARCH_FOR_THE_FREIGHT = 12;
    private static final int BRING_THE_DOCUMENT = 13;

    private Katenar() {
        addStartNpc(KATENAR);
        addTalkId(KATENAR);
        addFirstTalkId(KATENAR);
        addSpawnId(KATENAR);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "CREATED_50": {
                npc.deleteMe();
                break;
            }
            case "GOOD_LUCK": {
                if (isAtStep(player, BRING_THE_DOCUMENT)) {
                    npc.say(ChatType.NPC_GENERAL, NpcStringId.GOOD_LUCK);
                    npc.deleteMe();
                }
                break;
            }
        }

        return null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player talker) {
        if (isAtStep(talker, BRING_THE_DOCUMENT)) {
            return "32242-04.html";
        }
        if (!isAtStep(talker, SEARCH_FOR_THE_FREIGHT)) {
            return getNoQuestMsg(talker);
        }

        final QuestState qs = progressOf(talker);
        if (qs.getInt(Q00065_CertifiedSoulBreaker.ANGEL_DEFEATED.name()) == 0) {
            return "32242-01.html";
        }

        giveItems(talker, SEALED_DOCUMENT, 1);
        qs.setCond(BRING_THE_DOCUMENT, true);
        return Q00065_CertifiedSoulBreaker.CALLS_OF_KATENAR.of(npc).isCalledBy(talker)
                ? "32242-02.html"
                : "32242-03.html";
    }

    @Override
    public void onSpawn(Npc npc) {
        startQuestTimer("CREATED_50", 50000, npc, null);
        npc.say(ChatType.NPC_GENERAL, NpcStringId.I_AM_LATE);
    }

    private static boolean isAtStep(Player player, int step) {
        final QuestState qs = progressOf(player);
        return (qs != null) && qs.isStarted() && qs.isCond(step);
    }

    private static QuestState progressOf(Player player) {
        return player.getQuestState(Q00065_CertifiedSoulBreaker.class.getSimpleName());
    }

    public static void main(String[] args) {
        new Katenar();
    }
}
