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
package app.l2nx.highfive.scripts.quests.Q00702_ATrapForRevenge;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;

/**
 * A Trap for Revenge (702)
 * @author malyelfik
 */
public class Q00702_ATrapForRevenge extends Quest {
    // NPC
    private static final int PLENOS = 32563;
    private static final int LEKON = 32557;
    private static final int TENIUS = 32555;
    private static final int[] MONSTERS = {22612, 22613, 25632, 22610, 22611, 25631, 25626};

    // Items
    private static final int DRAKES_FLESH = 13877;
    private static final int ROTTEN_BLOOD = 13878;
    private static final int BAIT_FOR_DRAKES = 13879;
    private static final int VARIANT_DRAKE_WING_HORNS = 13880;
    private static final int EXTRACTED_RED_STAR_STONE = 14009;

    public Q00702_ATrapForRevenge() {
        super(702);
        addStartNpc(PLENOS);
        addTalkId(PLENOS, LEKON, TENIUS);
        addKillId(MONSTERS);
        registerQuestItems(DRAKES_FLESH, ROTTEN_BLOOD, BAIT_FOR_DRAKES, VARIANT_DRAKE_WING_HORNS);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;
        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return getNoQuestMsg(player);
        }

        if (event.equalsIgnoreCase("32563-04.htm")) {
            qs.startQuest();
        } else if (event.equalsIgnoreCase("32563-07.html")) {
            htmltext = hasQuestItems(player, DRAKES_FLESH) ? "32563-08.html" : "32563-07.html";
        } else if (event.equalsIgnoreCase("32563-09.html")) {
            giveAdena(player, getQuestItemsCount(player, DRAKES_FLESH) * 100, false);
            takeItems(player, DRAKES_FLESH, -1);
        } else if (event.equalsIgnoreCase("32563-11.html")) {
            if (hasQuestItems(player, VARIANT_DRAKE_WING_HORNS)) {
                giveAdena(player, getQuestItemsCount(player, VARIANT_DRAKE_WING_HORNS) * 200000, false);
                takeItems(player, VARIANT_DRAKE_WING_HORNS, -1);
                htmltext = "32563-12.html";
            } else {
                htmltext = "32563-11.html";
            }
        } else if (event.equalsIgnoreCase("32563-14.html")) {
            qs.exitQuest(true, true);
        } else if (event.equalsIgnoreCase("32557-03.html")) {
            if (!hasQuestItems(player, ROTTEN_BLOOD) && (getQuestItemsCount(player, EXTRACTED_RED_STAR_STONE) < 100)) {
                htmltext = "32557-03.html";
            } else if (hasQuestItems(player, ROTTEN_BLOOD)
                    && (getQuestItemsCount(player, EXTRACTED_RED_STAR_STONE) < 100)) {
                htmltext = "32557-04.html";
            } else if (!hasQuestItems(player, ROTTEN_BLOOD)
                    && (getQuestItemsCount(player, EXTRACTED_RED_STAR_STONE) >= 100)) {
                htmltext = "32557-05.html";
            } else if (hasQuestItems(player, ROTTEN_BLOOD)
                    && (getQuestItemsCount(player, EXTRACTED_RED_STAR_STONE) >= 100)) {
                giveItems(player, BAIT_FOR_DRAKES, 1);
                takeItems(player, ROTTEN_BLOOD, 1);
                takeItems(player, EXTRACTED_RED_STAR_STONE, 100);
                htmltext = "32557-06.html";
            }
        } else if (event.equalsIgnoreCase("32555-03.html")) {
            qs.setCond(2, true);
        } else if (event.equalsIgnoreCase("32555-05.html")) {
            qs.exitQuest(true, true);
        } else if (event.equalsIgnoreCase("32555-06.html")) {
            if (getQuestItemsCount(player, DRAKES_FLESH) < 100) {
                htmltext = "32555-06.html";
            } else {
                htmltext = "32555-07.html";
            }
        } else if (event.equalsIgnoreCase("32555-08.html")) {
            if (!takeItems(player, DRAKES_FLESH, 100)) {
                return "32555-06.html";
            }

            giveItems(player, ROTTEN_BLOOD, 1);
        } else if (event.equalsIgnoreCase("32555-10.html")) {
            if (hasQuestItems(player, VARIANT_DRAKE_WING_HORNS)) {
                htmltext = "32555-11.html";
            } else {
                htmltext = "32555-10.html";
            }
        } else if (event.equalsIgnoreCase("32555-15.html")) {
            if (!takeItems(player, VARIANT_DRAKE_WING_HORNS, 1)) {
                return "32555-10.html";
            }

            final int i0 = getRandom(1000);
            final int i1 = getRandom(1000);
            if ((i0 >= 500) && (i1 >= 600)) {
                giveAdena(player, getRandom(49917) + 125000, false);
                if (i1 < 720) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9629, getRandom(3) + 1);
                } else if (i1 < 840) {
                    giveItems(player, 9629, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                } else if (i1 < 960) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                } else if (i1 < 1000) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9629, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                }

                htmltext = "32555-15.html";
            } else if ((i0 >= 500) && (i1 < 600)) {
                giveAdena(player, getRandom(49917) + 125000, false);
                if (i1 < 210) {
                    // Do nothing.
                } else if (i1 < 340) {
                    giveItems(player, 9628, getRandom(3) + 1);
                } else if (i1 < 470) {
                    giveItems(player, 9629, getRandom(3) + 1);
                } else if (i1 < 600) {
                    giveItems(player, 9630, getRandom(3) + 1);
                }

                htmltext = "32555-16.html";
            } else if ((i0 < 500) && (i1 >= 600)) {
                giveAdena(player, getRandom(49917) + 25000, false);
                if (i1 < 720) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9629, getRandom(3) + 1);
                } else if (i1 < 840) {
                    giveItems(player, 9629, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                } else if (i1 < 960) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                } else if (i1 < 1000) {
                    giveItems(player, 9628, getRandom(3) + 1);
                    giveItems(player, 9629, getRandom(3) + 1);
                    giveItems(player, 9630, getRandom(3) + 1);
                }

                htmltext = "32555-17.html";
            } else if ((i0 < 500) && (i1 < 600)) {
                giveAdena(player, getRandom(49917) + 25000, false);
                if (i1 < 210) {
                    // Do nothing.
                } else if (i1 < 340) {
                    giveItems(player, 9628, getRandom(3) + 1);
                } else if (i1 < 470) {
                    giveItems(player, 9629, getRandom(3) + 1);
                } else if (i1 < 600) {
                    giveItems(player, 9630, getRandom(3) + 1);
                }

                htmltext = "32555-18.html";
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final QuestState qs = getRandomPartyMemberState(player, 2, npc);
        if (qs == null) {
            return;
        }

        final Player partyMember = qs.getPlayer();
        final int chance = getRandom(1000);
        switch (npc.getId()) {
            case 22612: {
                if (chance < 413) {
                    collectItems(partyMember, DRAKES_FLESH, 2);
                } else {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 22613: {
                if (chance < 440) {
                    collectItems(partyMember, DRAKES_FLESH, 2);
                } else {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 25632: {
                if (chance < 996) {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 22610: {
                if (chance < 485) {
                    collectItems(partyMember, DRAKES_FLESH, 2);
                } else {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 22611: {
                if (chance < 451) {
                    collectItems(partyMember, DRAKES_FLESH, 2);
                } else {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 25631: {
                if (chance < 485) {
                    collectItems(partyMember, DRAKES_FLESH, 2);
                } else {
                    collectItems(partyMember, DRAKES_FLESH, 1);
                }
                break;
            }
            case 25626: {
                int count = 0;
                if (chance < 708) {
                    count = getRandom(2) + 1;
                } else if (chance < 978) {
                    count = getRandom(3) + 3;
                } else if (chance < 994) {
                    count = getRandom(4) + 6;
                } else if (chance < 998) {
                    count = getRandom(4) + 10;
                } else if (chance < 1000) {
                    count = getRandom(5) + 14;
                }

                collectItems(partyMember, VARIANT_DRAKE_WING_HORNS, count);
                break;
            }
        }

        playSound(partyMember, QuestSound.ITEMSOUND_QUEST_ITEMGET);
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        if (npc.getId() == PLENOS) {
            switch (qs.getState()) {
                case State.CREATED: {
                    final QuestState prev = player.getQuestState(Q10273_GoodDayToFly.class.getSimpleName());
                    htmltext = ((prev != null) && prev.isCompleted() && (player.getLevel() >= 78))
                            ? "32563-01.htm"
                            : "32563-02.htm";
                    break;
                }
                case State.STARTED: {
                    htmltext = (qs.isCond(1)) ? "32563-05.html" : "32563-06.html";
                    break;
                }
            }
        }

        if (qs.getState() == State.STARTED) {
            if (npc.getId() == LEKON) {
                switch (qs.getCond()) {
                    case 1: {
                        htmltext = "32557-01.html";
                        break;
                    }
                    case 2: {
                        htmltext = "32557-02.html";
                        break;
                    }
                }
            } else if (npc.getId() == TENIUS) {
                switch (qs.getCond()) {
                    case 1: {
                        htmltext = "32555-01.html";
                        break;
                    }
                    case 2: {
                        htmltext = "32555-04.html";
                        break;
                    }
                }
            }
        }

        return htmltext;
    }
}
