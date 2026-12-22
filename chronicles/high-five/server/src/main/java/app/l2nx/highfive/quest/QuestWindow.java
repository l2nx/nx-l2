/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.NpcStringId.NSLocalisation;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.script.Scripts;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.SortedSet;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The quest list of an NPC and the talk about one quest, for old and new scripts alike. */
@Component
@RequiredArgsConstructor
class QuestWindow {
    private static final int TO_LEAD_AND_BE_LED = 118;
    private static final int THE_LEADER_AND_THE_FOLLOWER = 123;
    private static final int TUTORIAL = 255;
    private static final int LAST_QUEST = 19_999;
    private static final int MAX_ACTIVE_QUESTS = 40;
    private static final int HEAVY = 3;
    private static final Comparator<Quest> BY_NUMBER =
            Comparator.comparingInt(Quest::getId).thenComparing(Quest::getName);

    private final Scripts scripts;

    /** Quests that start at the NPC or that the player has and may talk about here; a single one opens at once. */
    void list(Player player, Npc npc) {
        final SortedSet<Quest> quests = new TreeSet<>(BY_NUMBER);
        for (AbstractEventListener listener : npc.getTemplate().getListeners(EventType.ON_NPC_TALK)) {
            if ((listener.getOwner() instanceof Quest quest)
                    && isQuest(quest)
                    && player.hasQuestState(quest.getName())) {
                quests.add(quest);
            }
        }
        for (AbstractEventListener listener : npc.getListeners(EventType.ON_NPC_QUEST_START)) {
            if ((listener.getOwner() instanceof Quest quest) && isQuest(quest)) {
                quests.add(quest);
            }
        }

        if (quests.stream().noneMatch(quest -> quest.canStartQuest(player))) {
            showNoQuest(player, npc);
        } else if ((quests.size() > 1)
                || (hasApprenticeOnline(player)
                        && quests.stream().anyMatch(quest -> quest.getId() == TO_LEAD_AND_BE_LED))) {
            showChoice(player, npc, quests);
        } else {
            talk(player, npc, quests.getFirst().getName());
        }
    }

    void talk(Player player, Npc npc, String scriptName) {
        final Quest quest = ScriptManager.getInstance().getScript(scriptName);
        if ((quest != null) && isQuest(quest) && !mayTalk(player, npc, quest)) {
            return;
        }

        if (scripts.owns(scriptName)) {
            if (!scripts.talk(scriptName, player, npc)) {
                showNoQuest(player, npc);
            }
        } else if (quest != null) {
            quest.notifyTalk(npc, player);
        } else {
            showNoQuest(player, npc);
        }
    }

    private static boolean mayTalk(Player player, Npc npc, Quest quest) {
        if ((player.getWeightPenalty() >= HEAVY) || !player.isInventoryUnder90(true)) {
            player.getPort().emit(MessageShown.of(MessageKey.INVENTORY_NEARLY_FULL));
            return false;
        }

        if (!player.hasQuestState(quest.getName())
                && (player.getAllActiveQuests().size() >= MAX_ACTIVE_QUESTS)) {
            final HtmlDialog full = new HtmlDialog(npc.getObjectId());
            full.setFile(player, "data/html/fullquest.html");
            player.showHtml(full);
            return false;
        }
        return true;
    }

    private static void showNoQuest(Player player, Npc npc) {
        npc.insertObjectIdAndShowChatWindow(player, Quest.getNoQuestMsg(player));
    }

    private static void showChoice(Player player, Npc npc, Collection<Quest> quests) {
        final boolean sponsor = hasApprenticeOnline(player);
        final StringBuilder html = new StringBuilder("<html><body>");
        for (Quest quest : quests) {
            if (quest.getId() == TUTORIAL) {
                continue;
            }

            final String title = title(player, quest);
            html.append("<a action=\"bypass npc_")
                    .append(npc.getObjectId())
                    .append("_Script ")
                    .append(quest.getName())
                    .append("\">[")
                    .append(title)
                    .append("]</a><br>");
            if (sponsor && ((quest.getId() == TO_LEAD_AND_BE_LED) || (quest.getId() == THE_LEADER_AND_THE_FOLLOWER))) {
                html.append("<a action=\"bypass Script ")
                        .append(quest.getName())
                        .append(" sponsor\">[")
                        .append(title)
                        .append(" (Sponsor)]</a><br>");
            }
        }
        html.append("</body></html>");
        npc.insertObjectIdAndShowChatWindow(player, html.toString());
    }

    /** With the state of the quest; the client has the titles of the quests it knows. */
    private static String title(Player player, Quest quest) {
        final QuestState state = player.getQuestState(quest.getName());
        final boolean started = (state != null) && state.isStarted();
        final boolean completed = (state != null) && state.isCompleted();
        if (quest.isCustomQuest()) {
            return quest.getPath() + (started ? " (In Progress)" : completed ? " (Done)" : "");
        }

        final String text = quest.getNpcStringId() + (started ? "02" : completed ? "03" : "01");
        if (MultilingualSupportConfig.MULTILANG_ENABLE) {
            final NpcStringId known = NpcStringId.getNpcStringId(Integer.parseInt(text));
            final NSLocalisation translated = (known == null) ? null : known.getLocalisation(player.getLang());
            if (translated != null) {
                return translated.getLocalisation(Collections.emptyList());
            }
        }
        return "<fstring>" + text + "</fstring>";
    }

    private static boolean hasApprenticeOnline(Player player) {
        return World.getPlayer(ClanMemberships.apprenticeIdOf(player)) != null;
    }

    /** Other scripts have numbers outside this range. */
    private static boolean isQuest(Quest quest) {
        return (quest.getId() > 0) && (quest.getId() <= LAST_QUEST);
    }
}
