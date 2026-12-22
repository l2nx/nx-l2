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
package app.l2nx.highfive.html;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.model.PageLinks;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import java.util.regex.Matcher;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/** Without an NPC (handle 0) the links work at any distance. */
@Slf4j
public final class HtmlDialog {
    public static final char VAR_PARAM_START_CHAR = '$';
    private static final int MAX_CHARS = 17_200;

    @Getter
    private final HtmlActionScope scope;

    @Getter
    private final int npcHandle;

    private final int itemId;
    private final int questId;

    @Getter
    private String html;

    private boolean actionsAllowed = true;
    /** For the log; {@code null} for a page built in code. */
    private String file;

    private HtmlDialog(HtmlActionScope scope, int npcHandle, int itemId, int questId) {
        this.scope = scope;
        this.npcHandle = npcHandle;
        this.itemId = itemId;
        this.questId = questId;
    }

    public HtmlDialog() {
        this(0);
    }

    public HtmlDialog(int npcHandle) {
        this(HtmlActionScope.NPC_HTML, npcHandle, 0, 0);
    }

    public HtmlDialog(String html) {
        this(0, html);
    }

    public HtmlDialog(int npcHandle, String html) {
        this(npcHandle);
        setHtml(html);
    }

    public static HtmlDialog ofItem(int itemId) {
        return new HtmlDialog(HtmlActionScope.NPC_ITEM_HTML, 0, itemId, 0);
    }

    public static HtmlDialog ofItem(int itemId, String html) {
        final HtmlDialog dialog = ofItem(itemId);
        dialog.setHtml(html);
        return dialog;
    }

    public static HtmlDialog ofQuest(int npcHandle, int questId) {
        return new HtmlDialog(HtmlActionScope.NPC_QUEST_HTML, npcHandle, 0, questId);
    }

    public static HtmlDialog tutorial(String html) {
        final HtmlDialog dialog = new HtmlDialog(HtmlActionScope.TUTORIAL_HTML, 0, 0, 0);
        dialog.setHtml(html);
        return dialog;
    }

    /** For pages with text players wrote: a link in it does nothing. */
    public void refuseActions() {
        actionsAllowed = false;
    }

    public void setHtml(String html) {
        if (!html.contains("<html") && !html.startsWith("..\\L2")) {
            this.html = "<html><body>" + html + "</body></html>";
        } else {
            this.html = html;
        }
    }

    /** To call on the finished page: a longer one crashes the client. */
    public void cutToLimit() {
        if (html.length() > MAX_CHARS) {
            log.warn("A page of {} characters is cut: {}", html.length(), PageLinks.named(html, file));
            html = html.substring(0, MAX_CHARS);
        }
    }

    public boolean setFile(Player player, String path) {
        file = path;
        final String content = HtmCache.getInstance().getHtm(player, path);
        if (content == null) {
            setHtml("<html><body>My Text is missing:<br>" + path + "</body></html>");
            log.warn("Missing html page {}", path);
            return false;
        }

        setHtml(content);
        return true;
    }

    /** A {@code null} value renders as empty text. */
    public void replace(String pattern, String value) {
        final String text = value == null ? "" : value;
        html = html.replaceAll(pattern, Matcher.quoteReplacement(text));
    }

    public void replace(String pattern, CharSequence value) {
        replace(pattern, value == null ? null : value.toString());
    }

    public void replace(String pattern, boolean value) {
        replace(pattern, String.valueOf(value));
    }

    public void replace(String pattern, int value) {
        replace(pattern, String.valueOf(value));
    }

    public void replace(String pattern, long value) {
        replace(pattern, String.valueOf(value));
    }

    public void replace(String pattern, double value) {
        replace(pattern, String.valueOf(value));
    }

    public PageLinks links() {
        return actionsAllowed ? PageLinks.of(html, file) : PageLinks.NONE;
    }

    public HtmlDialogShown shown() {
        return HtmlDialogShown.builder()
                .scope(scope)
                .npcHandle(npcHandle)
                .itemId(itemId)
                .questId(questId)
                .html(html)
                .build();
    }
}
