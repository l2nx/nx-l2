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
package app.l2nx.highfive.scripts.quests.Q00172_NewHorizons;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;

/**
 * New Horizons (172)
 * @author malyelfik
 */
public class Q00172_NewHorizons extends Quest {
    // NPCs
    private static final int ZENYA = 32140;
    private static final int RAGARA = 32163;

    // Items
    private static final int SCROLL_OF_ESCAPE_GIRAN = 7559;
    private static final int MARK_OF_TRAVELER = 7570;

    // Misc
    private static final int MIN_LEVEL = 3;

    public Q00172_NewHorizons() {
        super(172);
        addStartNpc(ZENYA);
        addTalkId(ZENYA, RAGARA);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        String htmltext = event;
        switch (event) {
            case "32140-04.htm": {
                qs.startQuest();
                break;
            }
            case "32163-02.html": {
                if (!qs.isStarted()) {
                    return null;
                }

                giveItems(player, SCROLL_OF_ESCAPE_GIRAN, 1);
                giveItems(player, MARK_OF_TRAVELER, 1);
                qs.exitQuest(false, true);
                break;
            }
            default: {
                htmltext = null;
                break;
            }
        }

        return htmltext;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (npc.getId()) {
            case ZENYA: {
                switch (qs.getState()) {
                    case State.CREATED: {
                        htmltext = (player.getRace() == Race.KAMAEL)
                                ? (player.getLevel() >= MIN_LEVEL) ? "32140-01.htm" : "32140-02.htm"
                                : "32140-03.htm";
                        break;
                    }
                    case State.STARTED: {
                        htmltext = "32140-05.html";
                        break;
                    }
                    case State.COMPLETED: {
                        htmltext = getAlreadyCompletedMsg(player);
                        break;
                    }
                }
                break;
            }
            case RAGARA: {
                if (qs.isStarted()) {
                    htmltext = "32163-01.html";
                }
                break;
            }
        }

        return htmltext;
    }
}
