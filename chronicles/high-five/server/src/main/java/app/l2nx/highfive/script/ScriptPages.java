/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import lombok.RequiredArgsConstructor;

/** The pages in the folder of one script. */
@RequiredArgsConstructor
final class ScriptPages {
    private static final String QUEST_PAGE = ".htm";

    private final String folder;

    /** 0 for a script without a quest. */
    private int questId;

    void useQuestWindow(int questId) {
        this.questId = questId;
    }

    int questId() {
        return questId;
    }

    boolean has(String page) {
        return HtmCache.getInstance().getHtm(null, path(page)) != null;
    }

    void open(Player player, Npc npc, String page) {
        final int npcHandle = npc.getObjectId();
        // The client has a window of its own for the offer of a quest; its pages are told by the ending.
        final HtmlDialog dialog = (questId != 0) && page.endsWith(QUEST_PAGE)
                ? HtmlDialog.ofQuest(npcHandle, questId)
                : new HtmlDialog(npcHandle);
        dialog.setFile(player, path(page));
        dialog.replace("%objectId%", npcHandle);
        dialog.replace("%playername%", player.getName());
        player.showHtml(dialog);
    }

    private String path(String page) {
        return "data/scripts/" + folder + "/" + page;
    }
}
