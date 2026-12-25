/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/** The pages in the folder of one script. */
@RequiredArgsConstructor
final class ScriptPages {
    private static final String QUEST_PAGE = ".htm";
    private static final Pattern PLACE = Pattern.compile("%(\\w+)%");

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

    /** @param values by the name of their place, without the percent signs; shown as text, whatever they hold */
    void open(Player player, Npc npc, String page, Map<String, String> values) {
        open(player, npc.getObjectId(), page, values);
    }

    /** @param npcHandle who shows the page, 0 for nobody */
    void open(Player player, int npcHandle, String page, Map<String, String> values) {
        // The client has a window of its own for the offer of a quest; its pages are told by the ending.
        final HtmlDialog dialog = (questId != 0) && page.endsWith(QUEST_PAGE)
                ? HtmlDialog.ofQuest(npcHandle, questId)
                : new HtmlDialog(npcHandle);
        dialog.setFile(player, path(page));
        // In one go: a value that looks like a place stays as it is.
        dialog.setHtml(PLACE.matcher(dialog.getHtml())
                .replaceAll(place -> Matcher.quoteReplacement(
                        switch (place.group(1)) {
                            case "objectId" -> String.valueOf(npcHandle);
                            case "playername" -> player.getName();
                            default ->
                                values.containsKey(place.group(1)) ? asText(values.get(place.group(1))) : place.group();
                        })));
        player.showHtml(dialog);
    }

    private static String asText(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String path(String page) {
        return "data/scripts/" + folder + "/" + page;
    }
}
