/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.util.HtmlUtil;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/** The pages in the folder of one script. */
@RequiredArgsConstructor
final class ScriptPages {
    /** In place of the handle of an NPC. */
    static final int NO_NPC = 0;

    private static final String QUEST_PAGE = ".htm";
    private static final Pattern PLACE = Pattern.compile("%(\\w+)%");

    /** Relative to the folder of all scripts. */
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

    /** Of the folder itself, without those of a folder inside it. */
    Set<String> all() {
        return HtmCache.getInstance().pagesIn("data/scripts/" + folder);
    }

    /** @param values by the name of their place, without the percent signs; shown as text, whatever they hold */
    void open(Player player, Npc npc, String page, Map<String, String> values) {
        open(player, npc.getObjectId(), page, values);
    }

    /** @param npcHandle who shows the page, {@link #NO_NPC} for nobody */
    void open(Player player, int npcHandle, String page, Map<String, String> values) {
        open(player, npcHandle, page, values, Map.of());
    }

    void open(Player player, int npcHandle, String page, Map<String, String> values, Map<String, String> markup) {
        // The client has a window of its own for the offer of a quest; its pages are told by the ending.
        final HtmlDialog dialog = (questId != 0) && page.endsWith(QUEST_PAGE)
                ? HtmlDialog.ofQuest(npcHandle, questId)
                : new HtmlDialog(npcHandle);
        fill(dialog, player, page, values, markup);
        player.showHtml(dialog);
    }

    void openOnBoard(Player player, Npc npc, String page, Map<String, String> values, Map<String, String> markup) {
        final HtmlDialog dialog = new HtmlDialog(npc.getObjectId());
        fill(dialog, player, page, values, markup);
        HtmlUtil.sendCBHtml(player, dialog.getHtml(), dialog.getNpcHandle());
    }

    private void fill(
            HtmlDialog dialog, Player player, String page, Map<String, String> values, Map<String, String> markup) {
        dialog.setFile(player, path(page));
        // In one go: a text that looks like a place stays as it is.
        dialog.setHtml(PLACE.matcher(dialog.getHtml())
                .replaceAll(place -> Matcher.quoteReplacement(
                        switch (place.group(1)) {
                            case "objectId" -> String.valueOf(dialog.getNpcHandle());
                            case "playername" -> player.getName();
                            default ->
                                values.containsKey(place.group(1))
                                        ? asText(values.get(place.group(1)))
                                        : markup.getOrDefault(place.group(1), place.group());
                        })));
    }

    private static String asText(String value) {
        return HtmlUtil.playerText(value.replace("&", "&amp;"));
    }

    private String path(String page) {
        return "data/scripts/" + folder + "/" + page;
    }
}
