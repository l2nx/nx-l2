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
package app.l2nx.highfive.scripts.quests.Q00146_TheZeroHour;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.scripts.quests.Q00109_InSearchOfTheNest.Q00109_InSearchOfTheNest;

/**
 * The Zero Hour (146)
 * @author Gnacik, malyelfik
 */
public class Q00146_TheZeroHour extends Quest {
    // NPCs
    private static final int KAHMAN = 31554;
    private static final int QUEEN_SHYEED = 25671;

    // Item
    private static final int KAHMANS_SUPPLY_BOX = 14849;
    private static final int FANG = 14859;

    public Q00146_TheZeroHour() {
        super(146);
        addStartNpc(KAHMAN);
        addTalkId(KAHMAN);
        addKillId(QUEEN_SHYEED);
        registerQuestItems(FANG);
    }

    @Override
    public int getNpcStringId() {
        return 640;
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return getNoQuestMsg(player);
        }

        if (event.equalsIgnoreCase("31554-03.htm")) {
            qs.startQuest();
        }

        return event;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final QuestState qs = getRandomPartyMemberState(killer, 1, npc);
        if ((qs != null) && !hasQuestItems(qs.getPlayer(), FANG)) {
            final Player partyMember = qs.getPlayer();
            giveItems(partyMember, FANG, 1);
            qs.setCond(2, true);
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                if (player.getLevel() < 81) {
                    htmltext = "31554-02.htm";
                } else {
                    final QuestState prev = player.getQuestState(Q00109_InSearchOfTheNest.class.getSimpleName());
                    if ((prev != null) && prev.isCompleted()) {
                        htmltext = "31554-01a.htm";
                    } else {
                        htmltext = "31554-04.html";
                    }
                }
                break;
            }
            case State.STARTED: {
                if (qs.isCond(1)) {
                    htmltext = "31554-06.html";
                } else {
                    giveItems(player, KAHMANS_SUPPLY_BOX, 1);
                    addExpAndSp(player, 154616, 12500);
                    qs.exitQuest(false, true);
                    htmltext = "31554-05.html";
                }
                break;
            }
            case State.COMPLETED: {
                htmltext = "31554-01b.htm";
                break;
            }
        }

        return htmltext;
    }
}
