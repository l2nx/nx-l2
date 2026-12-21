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
package app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcSay;
import app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest.Q00022_TragedyInVonHellmannForest;
import java.util.ArrayList;
import java.util.List;

/**
 * Hidden Truth (21)
 * @author xban1x
 */
public class Q00021_HiddenTruth extends Quest {
    // NPCs
    private static final int INNOCENTIN = 31328;
    private static final int AGRIPEL = 31348;
    private static final int BENEDICT = 31349;
    private static final int DOMINIC = 31350;
    private static final int MYSTERIOUS_WIZARD = 31522;
    private static final int TOMBSTONE = 31523;
    private static final int GHOST_OF_VON_HELLMAN = 31524;
    private static final int GHOST_OF_VON_HELLMANS_PAGE = 31525;
    private static final int BROKEN_BOOKSHELF = 31526;

    // Location
    private static final Location GHOST_LOC = new Location(51432, -54570, -3136, 0);
    private static final Location PAGE_LOC = new Location(51446, -54514, -3136, 0);

    // Items
    private static final int CROSS_OF_EINHASAD = 7140;
    private static final int CROSS_OF_EINHASAD2 = 7141;

    // Misc
    private static final int MIN_LEVEL = 63;
    private static final String PAGE_ROUTE_NAME = "rune_ghost1b";
    private static final int MAX_PAGES = 5;
    private static final String ROUTE_ENDED = "ROUTE_ENDED";
    private static boolean GHOST_SPAWNED = false;
    private final List<Npc> pages = new ArrayList<>();

    public Q00021_HiddenTruth() {
        super(21);
        addStartNpc(MYSTERIOUS_WIZARD);
        addTalkId(
                MYSTERIOUS_WIZARD,
                TOMBSTONE,
                GHOST_OF_VON_HELLMAN,
                GHOST_OF_VON_HELLMANS_PAGE,
                BROKEN_BOOKSHELF,
                AGRIPEL,
                BENEDICT,
                DOMINIC,
                INNOCENTIN);
        addRouteFinishedId(GHOST_OF_VON_HELLMANS_PAGE);
        addCreatureSeeId(GHOST_OF_VON_HELLMANS_PAGE);
        registerQuestItems(CROSS_OF_EINHASAD);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        // Before the quest state: the route end and the ghost despawn with no player, so a logout cancels neither.
        switch (event) {
            case "DESPAWN_GHOST": {
                GHOST_SPAWNED = false;
                npc.deleteMe();
                return null;
            }
            case "DESPAWN": {
                // The route end and the talk both start one; the page leaves at the first.
                if (pages.remove(npc)) {
                    npc.deleteMe();
                }
                return null;
            }
        }

        final QuestState qs = getQuestState(player, false);
        String htmltext = null;
        if (qs != null) {
            switch (event) {
                case "31328-02.html":
                case "31328-03.html":
                case "31328-04.html":
                case "31522-01.htm":
                case "31522-04.html":
                case "31523-02.html":
                case "31524-02.html":
                case "31524-03.html":
                case "31524-04.html":
                case "31524-05.html":
                case "31526-01.html":
                case "31526-02.html":
                case "31526-04.html":
                case "31526-05.html":
                case "31526-06.html":
                case "31526-12.html":
                case "31526-13.html": {
                    htmltext = event;
                    break;
                }
                case "31328-05.html": {
                    if ((qs.getCond() == 7) && hasQuestItems(player, CROSS_OF_EINHASAD)) {
                        giveItems(player, CROSS_OF_EINHASAD2, 1);
                        addExpAndSp(player, 131228, 11978);
                        qs.exitQuest(false, true);
                        htmltext = event;
                    }
                    break;
                }
                case "31522-02.htm": {
                    if (player.getLevel() < MIN_LEVEL) {
                        htmltext = "31522-03.htm";
                    } else {
                        qs.startQuest();
                        htmltext = event;
                    }
                    break;
                }
                case "31523-03.html": {
                    if (GHOST_SPAWNED) {
                        htmltext = "31523-04.html";
                        playSound(player, QuestSound.SKILLSOUND_HORROR_2);
                    } else {
                        final Npc ghost = addSpawn(GHOST_OF_VON_HELLMAN, GHOST_LOC, false, 0);
                        ghost.broadcastPacket(new NpcSay(
                                ghost.getObjectId(), ChatType.GENERAL, ghost.getId(), NpcStringId.WHO_AWOKE_ME));
                        GHOST_SPAWNED = true;
                        startQuestTimer("DESPAWN_GHOST", 1000 * 300, ghost, null);
                        qs.setCond(2);
                        playSound(player, QuestSound.SKILLSOUND_HORROR_2);
                        htmltext = event;
                    }
                    break;
                }
                case "31524-06.html": {
                    if (pages.size() < MAX_PAGES) {
                        final Npc page = addSpawn(GHOST_OF_VON_HELLMANS_PAGE, PAGE_LOC, false, 0);
                        pages.add(page);
                        page.setScriptValue(player.getObjectId());
                        page.broadcastPacket(new NpcSay(
                                        page.getObjectId(),
                                        ChatType.NPC_GENERAL,
                                        page.getId(),
                                        NpcStringId.MY_MASTER_HAS_INSTRUCTED_ME_TO_BE_YOUR_GUIDE_S1)
                                .addStringParameter(player.getName()));
                        WalkingManager.getInstance().startMoving(page, PAGE_ROUTE_NAME);
                        qs.setCond(3);
                        htmltext = event;
                    } else {
                        htmltext = "31524-06a.html";
                    }
                    break;
                }
                case "31526-03.html": {
                    playSound(player, QuestSound.ITEMSOUND_ARMOR_CLOTH);
                    htmltext = event;
                    break;
                }
                case "31526-07.html": {
                    qs.setCond(4);
                    htmltext = event;
                    break;
                }
                case "31526-08.html": {
                    if (!qs.isCond(5)) {
                        playSound(player, QuestSound.AMDSOUND_ED_CHIMES);
                        qs.setCond(5);
                        htmltext = event;
                    } else {
                        htmltext = "31526-09.html";
                    }
                    break;
                }
                case "31526-14.html": {
                    if (qs.getCond() != 5) {
                        return null;
                    }

                    giveItems(player, CROSS_OF_EINHASAD, 1);
                    qs.setCond(6);
                    htmltext = event;
                    break;
                }
            }
        }

        return htmltext;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (npc.getId()) {
            case MYSTERIOUS_WIZARD: {
                switch (qs.getState()) {
                    case State.CREATED: {
                        htmltext = "31522-01.htm";
                        break;
                    }
                    case State.STARTED: {
                        htmltext = "31522-05.html";
                        break;
                    }
                    case State.COMPLETED: {
                        htmltext = getAlreadyCompletedMsg(player);
                        break;
                    }
                }
                break;
            }
            case TOMBSTONE: {
                htmltext = "31523-01.html";
                break;
            }
            case GHOST_OF_VON_HELLMAN: {
                switch (qs.getCond()) {
                    case 2: {
                        htmltext = "31524-01.html";
                        break;
                    }
                    case 3: {
                        if (hasPage(player)) {
                            htmltext = "31524-07b.html";
                        } else {
                            if (pages.size() < MAX_PAGES) {
                                final Npc page = addSpawn(GHOST_OF_VON_HELLMANS_PAGE, PAGE_LOC, true, 0);
                                pages.add(page);
                                page.setScriptValue(player.getObjectId());
                                WalkingManager.getInstance().startMoving(page, PAGE_ROUTE_NAME);
                                htmltext = "31524-07.html";
                            } else {
                                htmltext = "31524-07a.html";
                            }
                        }
                        break;
                    }
                    case 4: {
                        htmltext = "31524-07c.html";
                        break;
                    }
                }
                break;
            }
            case GHOST_OF_VON_HELLMANS_PAGE: {
                if (qs.isCond(3) && (npc.getScriptValue() == player.getObjectId())) {
                    if (npc.getVariables().getBoolean(ROUTE_ENDED, false)) {
                        htmltext = "31525-02.html";
                        startQuestTimer("DESPAWN", 3000, npc, player);
                    } else {
                        htmltext = "31525-01.html";
                    }
                }
                break;
            }
            case BROKEN_BOOKSHELF: {
                switch (qs.getCond()) {
                    case 3: {
                        htmltext = "31526-01.html";
                        break;
                    }
                    case 4: {
                        qs.setCond(5);
                        playSound(player, QuestSound.AMDSOUND_ED_CHIMES);
                        htmltext = "31526-10.html";
                        break;
                    }
                    case 5: {
                        htmltext = "31526-11.html";
                        break;
                    }
                    case 6: {
                        htmltext = "31526-15.html";
                        break;
                    }
                }
                break;
            }
            case AGRIPEL: {
                if (hasQuestItems(player, CROSS_OF_EINHASAD) && qs.isCond(6)) {
                    qs.set("AGRIPEL", "1");
                    if ((qs.getInt("AGRIPEL") == 1) && (qs.getInt("DOMINIC") == 1) && (qs.getInt("BENEDICT") == 1)) {
                        htmltext = "31348-03.html";
                        qs.setCond(7);
                    } else if ((qs.getInt("DOMINIC") == 1) || (qs.getInt("BENEDICT") == 1)) {
                        htmltext = "31348-02.html";
                    } else {
                        htmltext = "31348-01.html";
                    }
                } else if (qs.isCond(7)) {
                    htmltext = "31348-03.html";
                }
                break;
            }

            case BENEDICT: {
                if (hasQuestItems(player, CROSS_OF_EINHASAD) && qs.isCond(6)) {
                    qs.set("BENEDICT", "1");
                    if ((qs.getInt("AGRIPEL") == 1) && (qs.getInt("DOMINIC") == 1) && (qs.getInt("BENEDICT") == 1)) {
                        htmltext = "31349-03.html";
                        qs.setCond(7);
                    } else if ((qs.getInt("AGRIPEL") == 1) || (qs.getInt("DOMINIC") == 1)) {
                        htmltext = "31349-02.html";
                    } else {
                        htmltext = "31349-01.html";
                    }
                } else if (qs.isCond(7)) {
                    htmltext = "31349-03.html";
                }
                break;
            }
            case DOMINIC: {
                if (hasQuestItems(player, CROSS_OF_EINHASAD) && qs.isCond(6)) {
                    qs.set("DOMINIC", "1");
                    if ((qs.getInt("AGRIPEL") == 1) && (qs.getInt("DOMINIC") == 1) && (qs.getInt("BENEDICT") == 1)) {
                        htmltext = "31350-03.html";
                        qs.setCond(7);
                    } else if ((qs.getInt("AGRIPEL") == 1) || (qs.getInt("BENEDICT") == 1)) {
                        htmltext = "31350-02.html";
                    } else {
                        htmltext = "31350-01.html";
                    }
                } else if (qs.isCond(7)) {
                    htmltext = "31350-03.html";
                }
                break;
            }
            case INNOCENTIN: {
                if (qs.isCond(7) && hasQuestItems(player, CROSS_OF_EINHASAD)) {
                    htmltext = "31328-01.html";
                } else if (qs.isCompleted()) {
                    qs = player.getQuestState(Q00022_TragedyInVonHellmannForest.class.getSimpleName());
                    if (qs == null) {
                        htmltext = "31328-06.html";
                    }
                }
                break;
            }
        }

        return htmltext;
    }

    @Override
    public void onCreatureSee(Npc npc, Creature creature) {
        if (creature.isPlayer()) {
            playSound(creature.asPlayer(), QuestSound.HORROR_01);
        }
    }

    @Override
    public void onRouteFinished(Npc npc) {
        npc.getVariables().set(ROUTE_ENDED, true);
        startQuestTimer("DESPAWN", 15000, npc, null);
    }

    private boolean hasPage(Player player) {
        for (Npc page : pages) {
            if (page.getScriptValue() == player.getObjectId()) {
                return true;
            }
        }

        return false;
    }
}
