/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.model.OpenPages;
import app.l2nx.highfive.html.model.OpenPages.Page;
import app.l2nx.highfive.html.model.PageLinks;
import app.l2nx.highfive.html.model.PageLinks.OfferedLink;
import app.l2nx.highfive.html.view.TutorialClosed;
import java.util.Arrays;

/** What the open windows of a player offer. A client may only follow a link of a page the server sent it. */
public final class DialogWindows {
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
        final OpenPages open = OpenPages.KEY.get(player);
        if (open == null) {
            return null;
        }

        for (Page page : open.all()) {
            final FollowedLink followed = follow(open, page, link);
            if (followed != null) {
                return followed;
            }
        }
        return null;
    }

    /** @return {@code null} when the window is closed or does not offer the link */
    public static FollowedLink follow(Player player, HtmlActionScope scope, String link) {
        final OpenPages open = OpenPages.KEY.get(player);
        final Page page = (open == null) ? null : open.get(scope);
        return (page == null) ? null : follow(open, page, link);
    }

    /** A write of the community board, against the forms of the board page that is open. */
    public static boolean admitsForm(Player player, String... tokens) {
        final OpenPages open = OpenPages.KEY.get(player);
        final Page board = (open == null) ? null : open.get(HtmlActionScope.COMM_BOARD_HTML);
        return (board != null) && board.links().admitsForm(Arrays.asList(tokens));
    }

    /** @return the NPC of the last followed link, for a page that answers without knowing who was asked; 0 for none */
    public static int lastNpcHandle(Player player) {
        final OpenPages open = OpenPages.KEY.get(player);
        return (open == null) ? 0 : open.getLastNpcHandle();
    }

    private static void open(Player player, HtmlActionScope scope, int npcHandle, PageLinks links) {
        OpenPages open = OpenPages.KEY.get(player);
        if (open == null) {
            open = new OpenPages();
            OpenPages.KEY.attach(player, open);
        }

        open.put(
                scope,
                Page.builder()
                        .npcHandle(npcHandle)
                        .npcId(templateOf(npcHandle))
                        .links(links)
                        .build());
    }

    private static void close(Player player, HtmlActionScope scope) {
        final OpenPages open = OpenPages.KEY.get(player);
        if (open != null) {
            open.remove(scope);
        }
    }

    private static FollowedLink follow(OpenPages open, Page page, String link) {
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
}
