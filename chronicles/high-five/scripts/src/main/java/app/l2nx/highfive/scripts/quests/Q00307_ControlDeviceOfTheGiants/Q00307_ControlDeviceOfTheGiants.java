/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00307_ControlDeviceOfTheGiants;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.PartyDraw;

/**
 * Control Device of the Giants (307)
 * @author Gladicek, malyelfik
 */
public class Q00307_ControlDeviceOfTheGiants extends Quest {
    // NPC
    private static final int DROPH = 32711;

    // RB
    private static final int GORGOLOS = 25681;
    private static final int LAST_TITAN_UTENUS = 25684;
    private static final int GIANT_MARPANAK = 25680;
    private static final int HEKATON_PRIME = 25687;

    // Items
    private static final int SUPPORT_ITEMS = 14850;
    private static final int CET_1_SHEET = 14851;
    private static final int CET_2_SHEET = 14852;
    private static final int CET_3_SHEET = 14853;

    // Misc
    private static final int RESPAWN_DELAY = 3600000; // 1 hour
    private static Npc hekaton;

    public Q00307_ControlDeviceOfTheGiants() {
        super(307);
        addStartNpc(DROPH);
        addTalkId(DROPH);
        addKillId(GORGOLOS, LAST_TITAN_UTENUS, GIANT_MARPANAK, HEKATON_PRIME);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        String htmltext = event;
        switch (event) {
            case "32711-04.html": {
                if (player.getLevel() >= 79) {
                    qs.startQuest();
                    htmltext = hasQuestItems(player, CET_1_SHEET, CET_2_SHEET, CET_3_SHEET)
                            ? "32711-04a.html"
                            : "32711-04.html";
                }
                break;
            }
            case "32711-05a.html": {
                Radar.flag(player, 186214, 61591, -4152);
                break;
            }
            case "32711-05b.html": {
                Radar.flag(player, 187554, 60800, -4984);
                break;
            }
            case "32711-05c.html": {
                Radar.flag(player, 193432, 53922, -4368);
                break;
            }
            case "spawn": {
                if (!hasQuestItems(player, CET_1_SHEET, CET_2_SHEET, CET_3_SHEET)) {
                    return getNoQuestMsg(player);
                }

                if ((hekaton != null) && !hekaton.isDead()) {
                    return "32711-09.html";
                }

                if ((GlobalVariablesManager.getInstance().getLong("GiantsControlDeviceRespawn", 0)
                                - ClockBridge.wallMillis())
                        > 0) {
                    return "32711-09a.html";
                }

                takeItems(player, CET_1_SHEET, 1);
                takeItems(player, CET_2_SHEET, 1);
                takeItems(player, CET_3_SHEET, 1);
                hekaton = addSpawn(HEKATON_PRIME, 191777, 56197, -7624, 0, false, 0);
                htmltext = "32711-09.html";
                break;
            }
            case "32711-03.htm":
            case "32711-05.html":
            case "32711-06.html": {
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
    public void onKill(Npc npc, Player player, boolean isSummon) {
        if (npc.getId() == HEKATON_PRIME) {
            leadOnTheParty(npc, player);
            return;
        }

        final QuestState qs = getRandomPartyMemberState(player, 1, npc);
        if (qs == null) {
            return;
        }

        final Player partyMember = qs.getPlayer();
        switch (npc.getId()) {
            case GORGOLOS: {
                collectItems(partyMember, CET_1_SHEET, 1);
                playSound(partyMember, QuestSound.ITEMSOUND_QUEST_ITEMGET);
                break;
            }
            case LAST_TITAN_UTENUS: {
                collectItems(partyMember, CET_2_SHEET, 1);
                playSound(partyMember, QuestSound.ITEMSOUND_QUEST_ITEMGET);
                break;
            }
            case GIANT_MARPANAK: {
                collectItems(partyMember, CET_3_SHEET, 1);
                playSound(partyMember, QuestSound.ITEMSOUND_QUEST_ITEMGET);
                break;
            }
        }
    }

    /** All of it, not one drawn from it: a member far away takes nothing from the others. */
    private void leadOnTheParty(Npc hekaton, Player killer) {
        if (!killer.isInParty()) {
            return;
        }

        boolean isForTheQuest = false;
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            killer.getParty().collectMembers(members);
            for (Player member : members) {
                final QuestState qs = getQuestState(member, false);
                if ((qs != null) && qs.isCond(1)) {
                    isForTheQuest = true;
                    if (PartyDraw.isInReach(member, killer, hekaton)) {
                        qs.setCond(2, true);
                    }
                }
            }
        }

        if (isForTheQuest) {
            GlobalVariablesManager.getInstance()
                    .set("GiantsControlDeviceRespawn", Long.toString(ClockBridge.wallMillis() + RESPAWN_DELAY));
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                htmltext = (player.getLevel() >= 79) ? "32711-01.htm" : "32711-02.htm";
                break;
            }
            case State.STARTED: {
                if ((hekaton != null) && !hekaton.isDead()) {
                    htmltext = "32711-09.html";
                } else if (qs.isCond(1)) {
                    htmltext = !hasQuestItems(player, CET_1_SHEET, CET_2_SHEET, CET_3_SHEET)
                            ? "32711-07.html"
                            : "32711-08.html";
                } else if (qs.isCond(2)) {
                    giveItems(player, SUPPORT_ITEMS, 1);
                    qs.exitQuest(true, true);
                    htmltext = "32711-10.html";
                }
                break;
            }
        }

        return htmltext;
    }
}
