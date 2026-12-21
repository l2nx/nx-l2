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
package app.l2nx.highfive.scripts.quests.Q00110_ToThePrimevalIsle;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;

/**
 * To the Primeval Isle (110)
 * @author Adry_85
 */
public class Q00110_ToThePrimevalIsle extends Quest {
    // NPCs
    private static final int ANTON = 31338;
    private static final int MARQUEZ = 32113;

    // Item
    private static final int ANCIENT_BOOK = 8777;

    public Q00110_ToThePrimevalIsle() {
        super(110);
        addStartNpc(ANTON);
        addTalkId(ANTON, MARQUEZ);
        registerQuestItems(ANCIENT_BOOK);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return getNoQuestMsg(player);
        }

        switch (event) {
            case "31338-1.html": {
                if (!qs.isCreated()) {
                    return null;
                }

                giveItems(player, ANCIENT_BOOK, 1);
                qs.startQuest();
                break;
            }
            case "32113-2.html":
            case "32113-2a.html": {
                if (qs.getCond() != 1) {
                    return null;
                }

                giveAdena(player, 191678, true);
                addExpAndSp(player, 251602, 25245);
                qs.exitQuest(false, true);
                break;
            }
        }

        return event;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (npc.getId()) {
            case ANTON: {
                switch (qs.getState()) {
                    case State.CREATED: {
                        htmltext = (player.getLevel() < 75) ? "31338-0a.htm" : "31338-0b.htm";
                        break;
                    }
                    case State.STARTED: {
                        htmltext = "31338-1a.html";
                        break;
                    }
                    case State.COMPLETED: {
                        htmltext = getAlreadyCompletedMsg(player);
                        break;
                    }
                }
                break;
            }
            case MARQUEZ: {
                if (qs.isCond(1)) {
                    htmltext = "32113-1.html";
                }
                break;
            }
        }

        return htmltext;
    }
}
