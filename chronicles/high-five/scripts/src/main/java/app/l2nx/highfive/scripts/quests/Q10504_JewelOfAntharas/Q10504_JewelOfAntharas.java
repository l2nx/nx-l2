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
package app.l2nx.highfive.scripts.quests.Q10504_JewelOfAntharas;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.util.LocationUtil;

/**
 * Jewel of Antharas (10504)
 * @author Zoey76
 */
public class Q10504_JewelOfAntharas extends Quest {
    // NPC
    private static final int THEODRIC = 30755;

    // Monster
    private static final int ANTHARAS = 29068;

    // Items
    private static final int CLEAR_CRYSTAL = 21905;
    private static final int FILLED_CRYSTAL_ANTHARAS_ENERGY = 21907;
    private static final int JEWEL_OF_ANTHARAS = 21898;
    private static final int PORTAL_STONE = 3865;

    // Misc
    private static final int MIN_LEVEL = 84;

    public Q10504_JewelOfAntharas() {
        super(10504);
        addStartNpc(THEODRIC);
        addTalkId(THEODRIC);
        addKillId(ANTHARAS);
        registerQuestItems(CLEAR_CRYSTAL, FILLED_CRYSTAL_ANTHARAS_ENERGY);
    }

    @Override
    public void actionForEachPlayer(Player player, Npc npc, boolean isSummon) {
        final QuestState qs = getQuestState(player, false);
        if ((qs != null)
                && qs.isCond(1)
                && LocationUtil.checkIfInRange(PlayerConfig.ALT_PARTY_RANGE, npc, player, false)) {
            takeItems(player, CLEAR_CRYSTAL, -1);
            giveItems(player, FILLED_CRYSTAL_ANTHARAS_ENERGY, 1);
            playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
            qs.setCond(2, true);
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        String htmltext = null;
        if ((player.getLevel() >= MIN_LEVEL) && hasQuestItems(player, PORTAL_STONE)) {
            switch (event) {
                case "30755-05.htm":
                case "30755-06.htm": {
                    htmltext = event;
                    break;
                }
                case "30755-07.html": {
                    if (!qs.isCreated()) {
                        return null;
                    }

                    qs.startQuest();
                    giveItems(player, CLEAR_CRYSTAL, 1);
                    htmltext = event;
                    break;
                }
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        executeForEachPlayer(killer, npc, isSummon, true, true);
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                if (player.getLevel() < MIN_LEVEL) {
                    htmltext = "30755-02.html";
                } else if (!hasQuestItems(player, PORTAL_STONE)) {
                    htmltext = "30755-04.html";
                } else {
                    htmltext = "30755-01.htm";
                }
                break;
            }
            case State.STARTED: {
                switch (qs.getCond()) {
                    case 1: {
                        if (hasQuestItems(player, CLEAR_CRYSTAL)) {
                            htmltext = "30755-08.html";
                        } else {
                            giveItems(player, CLEAR_CRYSTAL, 1);
                            htmltext = "30755-09.html";
                        }
                        break;
                    }
                    case 2: {
                        giveItems(player, JEWEL_OF_ANTHARAS, 1);
                        playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
                        qs.exitQuest(false, true);
                        htmltext = "30755-10.html";
                        break;
                    }
                }
                break;
            }
            case State.COMPLETED: {
                htmltext = "30755-03.html";
                break;
            }
        }

        return htmltext;
    }
}
