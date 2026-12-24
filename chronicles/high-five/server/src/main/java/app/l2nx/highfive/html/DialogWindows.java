/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.model.PageLinks;
import app.l2nx.highfive.html.model.PageLinks.OfferedLink;
import app.l2nx.highfive.html.view.TutorialClosed;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/** What the open windows of a player offer. A client may only follow a link of a page the server sent it. */
public final class DialogWindows {
    private static final ComponentKey<OpenPages> OPEN_PAGES = ComponentKey.of(OpenPages.class);

    private DialogWindows() {}

    /** Shows the finished page; its links replace those of the page the window showed before. */
    public static void show(Player player, HtmlDialog dialog) {
        dialog.cutToLimit();
        open(player, dialog.getScope(), dialog.getNpcHandle(), dialog.links());
        player.getPort().emit(dialog.shown());
    }

    /** The caller sends the page itself. */
    public static void openBoard(Player player, int npcHandle, String html) {
        open(player, HtmlActionScope.COMM_BOARD_HTML, npcHandle, PageLinks.ofBoard(html));
    }

    public static void closeBoard(Player player) {
        close(player, HtmlActionScope.COMM_BOARD_HTML);
    }

    public static void closeTutorial(Player player) {
        close(player, HtmlActionScope.TUTORIAL_HTML);
        player.getPort().emit(TutorialClosed.INSTANCE);
    }

    /** @return {@code null} when no open window offers the link */
    public static FollowedLink follow(Player player, String link) {
        final OpenPages open = OPEN_PAGES.get(player);
        if (open == null) {
            return null;
        }

        for (OpenPages.Page page : open.all()) {
            final FollowedLink followed = follow(open, page, link);
            if (followed != null) {
                return followed;
            }
        }
        return null;
    }

    /** @return {@code null} when the window is closed or does not offer the link */
    public static FollowedLink follow(Player player, HtmlActionScope scope, String link) {
        final OpenPages open = OPEN_PAGES.get(player);
        final OpenPages.Page page = (open == null) ? null : open.get(scope);
        return (page == null) ? null : follow(open, page, link);
    }

    /** A write of the community board, against the forms of the board page that is open. */
    public static boolean admitsForm(Player player, String... tokens) {
        final OpenPages open = OPEN_PAGES.get(player);
        final OpenPages.Page board = (open == null) ? null : open.get(HtmlActionScope.COMM_BOARD_HTML);
        return (board != null) && board.links().admitsForm(Arrays.asList(tokens));
    }

    /** @return the NPC of the last followed link, for a page that answers without knowing who was asked; 0 for none */
    public static int lastNpcHandle(Player player) {
        final OpenPages open = OPEN_PAGES.get(player);
        return (open == null) ? 0 : open.getLastNpcHandle();
    }

    private static void open(Player player, HtmlActionScope scope, int npcHandle, PageLinks links) {
        OpenPages open = OPEN_PAGES.get(player);
        if (open == null) {
            open = new OpenPages();
            OPEN_PAGES.attach(player, open);
        }

        open.put(
                scope,
                OpenPages.Page.builder()
                        .npcHandle(npcHandle)
                        .npcId(templateOf(npcHandle))
                        .links(links)
                        .build());
    }

    private static void close(Player player, HtmlActionScope scope) {
        final OpenPages open = OPEN_PAGES.get(player);
        if (open != null) {
            open.remove(scope);
        }
    }

    private static FollowedLink follow(OpenPages open, OpenPages.Page page, String link) {
        final OfferedLink offered = page.links().find(link);
        if (offered == null) {
            return null;
        }

        open.setLastNpcHandle(page.npcHandle());
        final FollowedLink.FollowedLinkBuilder followed =
                FollowedLink.builder().action(offered.actionOf(link)).input(offered.inputOf(link));
        if (page.npcHandle() != 0) {
            return followed.npcHandle(page.npcHandle()).npcId(page.npcId()).build();
        }

        // A page of no NPC may still name one in a link.
        final int npcHandle = DialogLinks.npcHandle(link);
        return followed.npcHandle(npcHandle).npcId(templateOf(npcHandle)).build();
    }

    private static int templateOf(int npcHandle) {
        final WorldObject npc = World.findObject(npcHandle);
        return ((npc != null) && npc.isNpc()) ? npc.getId() : 0;
    }

    /** The page each window of a player shows. */
    private static final class OpenPages {
        private final Map<HtmlActionScope, Page> pages = new EnumMap<>(HtmlActionScope.class);

        /** The NPC of the last followed link, 0 for none. */
        @Getter
        @Setter
        private int lastNpcHandle;

        public void put(HtmlActionScope scope, Page page) {
            pages.put(scope, page);
        }

        public void remove(HtmlActionScope scope) {
            pages.remove(scope);
        }

        /** @return {@code null} when the window is closed */
        public Page get(HtmlActionScope scope) {
            return pages.get(scope);
        }

        public Collection<Page> all() {
            return pages.values();
        }

        /**
         * @param npcHandle 0 for a page of no NPC
         * @param npcId the template of that NPC when the page was shown
         */
        @Builder(toBuilder = true)
        public record Page(int npcHandle, int npcId, PageLinks links) {}
    }

    /**
     * An offered link the player clicked.
     *
     * @param input what the player typed, {@code null} for none
     * @param npcHandle the NPC whose page offered it, 0 for a page of no NPC
     * @param npcId the template of that NPC when the page was shown; a handle is given out again some time after it is freed
     */
    @Builder(toBuilder = true)
    public record FollowedLink(DialogAction action, String input, int npcHandle, int npcId) {}
}
