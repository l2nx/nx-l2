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
package app.l2nx.highfive.scripts.quests.Q00263_OrcSubjugation;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import java.util.HashMap;
import java.util.Map;

/**
 * Orc Subjugation (263)
 * @author ivantotov
 */
public class Q00263_OrcSubjugation extends Quest {
    // NPCs
    private static final int KAYLEEN = 30346;

    // Items
    private static final int ORC_AMULET = 1116;
    private static final int ORC_NECKLACE = 1117;

    // Misc
    private static final int MIN_LEVEL = 8;

    // Monsters
    private static final Map<Integer, Integer> MONSTERS = new HashMap<>();

    static {
        MONSTERS.put(20385, ORC_AMULET); // Balor Orc Archer
        MONSTERS.put(20386, ORC_NECKLACE); // Balor Orc Fighter
        MONSTERS.put(20387, ORC_NECKLACE); // Balor Orc Fighter Leader
        MONSTERS.put(20388, ORC_NECKLACE); // Balor Orc Lieutenant
    }

    public Q00263_OrcSubjugation() {
        super(263);
        addStartNpc(KAYLEEN);
        addTalkId(KAYLEEN);
        addKillId(MONSTERS.keySet());
        registerQuestItems(ORC_AMULET, ORC_NECKLACE);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        String htmltext = null;
        if (qs == null) {
            return htmltext;
        }

        switch (event) {
            case "30346-04.htm": {
                qs.startQuest();
                htmltext = event;
                break;
            }
            case "30346-07.html": {
                qs.exitQuest(true, true);
                htmltext = event;
                break;
            }
            case "30346-08.html": {
                htmltext = event;
                break;
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final QuestState qs = getQuestState(killer, false);
        if ((qs != null) && (getRandom(10) > 4)) {
            collectItems(killer, MONSTERS.get(npc.getId()), 1);
            playSound(killer, QuestSound.ITEMSOUND_QUEST_ITEMGET);
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                htmltext = (player.getRace() == Race.DARK_ELF)
                        ? (player.getLevel() >= MIN_LEVEL) ? "30346-03.htm" : "30346-02.htm"
                        : "30346-01.htm";
                break;
            }
            case State.STARTED: {
                if (hasAtLeastOneQuestItem(player, getRegisteredItemIds())) {
                    final long amulets = getQuestItemsCount(player, ORC_AMULET);
                    final long necklaces = getQuestItemsCount(player, ORC_NECKLACE);
                    giveAdena(
                            player,
                            ((amulets * 20) + (necklaces * 30) + ((amulets + necklaces) >= 10 ? 1100 : 0)),
                            true);
                    takeItems(player, -1, getRegisteredItemIds());
                    htmltext = "30346-06.html";
                } else {
                    htmltext = "30346-05.html";
                }
                break;
            }
        }

        return htmltext;
    }
}
