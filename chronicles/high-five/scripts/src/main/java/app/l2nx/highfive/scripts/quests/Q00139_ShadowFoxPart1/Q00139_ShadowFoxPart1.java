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
package app.l2nx.highfive.scripts.quests.Q00139_ShadowFoxPart1;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2.Q00138_TempleChampionPart2;

/**
 * Shadow Fox - 1 (139)
 * @author Nono
 */
public class Q00139_ShadowFoxPart1 extends Quest {
    // NPC
    private static final int MIA = 30896;

    // Monsters
    private static final int[] MOBS = {
        20784, // Tasaba Lizardman
        20785, // Tasaba Lizardman Shaman
        21639, // Tasaba Lizardman
        21640, // Tasaba Lizardman Shaman
    };

    // Items
    private static final int FRAGMENT = 10345;
    private static final int CHEST = 10346;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int MAX_REWARD_LEVEL = 42;
    private static final int DROP_CHANCE = 68;

    public Q00139_ShadowFoxPart1() {
        super(139);
        addStartNpc(MIA);
        addTalkId(MIA);
        addKillId(MOBS);
        registerQuestItems(FRAGMENT, CHEST);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        String htmltext = event;
        switch (event) {
            case "30896-02.htm": {
                if (player.getLevel() < MIN_LEVEL) {
                    htmltext = "30896-03.htm";
                }
                break;
            }
            case "30896-04.htm": {
                qs.startQuest();
                break;
            }
            case "30896-11.html": {
                // At cond 2 the same variable means that the fragments were handed in.
                if (qs.getCond() != 1) {
                    return null;
                }

                qs.set("talk", "1");
                break;
            }
            case "30896-13.html": {
                qs.setCond(2, true);
                qs.unset("talk");
                break;
            }
            case "30896-17.html": {
                if ((qs.getCond() != 2)
                        || (getQuestItemsCount(player, FRAGMENT) < 10)
                        || !hasQuestItems(player, CHEST)) {
                    return "30896-14.html";
                }

                if (getRandom(20) < 3) {
                    takeItems(player, FRAGMENT, 10);
                    takeItems(player, CHEST, 1);
                    return "30896-16.html";
                }

                takeItems(player, FRAGMENT, -1);
                takeItems(player, CHEST, -1);
                qs.set("talk", "1");
                break;
            }
            case "30896-19.html": {
                if ((qs.getCond() != 2) || !qs.isSet("talk")) {
                    return null;
                }

                giveAdena(player, 14050, true);
                if (player.getLevel() <= MAX_REWARD_LEVEL) {
                    addExpAndSp(player, 30000, 2000);
                }

                qs.exitQuest(false, true);
                break;
            }
            case "30896-06.html":
            case "30896-07.html":
            case "30896-08.html":
            case "30896-09.html":
            case "30896-10.html":
            case "30896-12.html":
            case "30896-18.html": {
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
        final Player member = getRandomPartyMember(player, 2);
        if (member == null) {
            return;
        }

        final QuestState qs = getQuestState(member, false);
        if (!qs.isSet("talk") && (getRandom(100) < DROP_CHANCE)) {
            final int itemId = (getRandom(11) == 0) ? CHEST : FRAGMENT;
            giveItems(player, itemId, 1);
            playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                final QuestState qst = player.getQuestState(Q00138_TempleChampionPart2.class.getSimpleName());
                htmltext = ((qst != null) && qst.isCompleted()) ? "30896-01.htm" : "30896-00.html";
                break;
            }
            case State.STARTED: {
                switch (qs.getCond()) {
                    case 1: {
                        htmltext = qs.isSet("talk") ? "30896-11.html" : "30896-05.html";
                        break;
                    }
                    case 2: {
                        htmltext = qs.isSet("talk")
                                ? "30896-18.html"
                                : ((getQuestItemsCount(player, FRAGMENT) >= 10)
                                                && (getQuestItemsCount(player, CHEST) >= 1))
                                        ? "30896-15.html"
                                        : "30896-14.html";
                        break;
                    }
                }
                break;
            }
            case State.COMPLETED: {
                htmltext = getAlreadyCompletedMsg(player);
                break;
            }
        }

        return htmltext;
    }
}
