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

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import java.util.HashMap;
import java.util.Map;

/**
 * Trade With The Ivory Tower (262)
 * @author ivantotov
 */
public class Q00262_TradeWithTheIvoryTower extends Quest {
    // NPCs
    private static final int VOLLODOS = 30137;

    // Items
    private static final int SPORE_SAC = 707;

    // Misc
    private static final int MIN_LEVEL = 8;
    private static final int REQUIRED_ITEM_COUNT = 10;

    // Monsters
    private static final Map<Integer, Integer> MOBS_SAC = new HashMap<>();

    static {
        MOBS_SAC.put(20007, 3); // Green Fungus
        MOBS_SAC.put(20400, 4); // Blood Fungus
    }

    public Q00262_TradeWithTheIvoryTower() {
        super(262);
        addStartNpc(VOLLODOS);
        addTalkId(VOLLODOS);
        addKillId(MOBS_SAC.keySet());
        registerQuestItems(SPORE_SAC);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if ((qs != null) && event.equalsIgnoreCase("30137-03.htm")) {
            qs.startQuest();
            return event;
        }

        return null;
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final Player partyMember = getRandomPartyMember(player, 1);
        if (partyMember == null) {
            return;
        }

        final QuestState qs = getQuestState(partyMember, false);
        if (getRandom(10) < MOBS_SAC.get(npc.getId())) {
            rewardItems(partyMember, SPORE_SAC, 1);
            if (getQuestItemsCount(partyMember, SPORE_SAC) >= REQUIRED_ITEM_COUNT) {
                qs.setCond(2, true);
            } else {
                playSound(partyMember, QuestSound.ITEMSOUND_QUEST_ITEMGET);
            }
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                htmltext = player.getLevel() >= MIN_LEVEL ? "30137-02.htm" : "30137-01.htm";
                break;
            }
            case State.STARTED: {
                switch (qs.getCond()) {
                    case 1: {
                        if (getQuestItemsCount(player, SPORE_SAC) < REQUIRED_ITEM_COUNT) {
                            htmltext = "30137-04.html";
                        }
                        break;
                    }
                    case 2: {
                        if (getQuestItemsCount(player, SPORE_SAC) >= REQUIRED_ITEM_COUNT) {
                            htmltext = "30137-05.html";
                            giveAdena(player, 3000, true);
                            qs.exitQuest(true, true);
                        }
                        break;
                    }
                }
                break;
            }
        }

        return htmltext;
    }
}
