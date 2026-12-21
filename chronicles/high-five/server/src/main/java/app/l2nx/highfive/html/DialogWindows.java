/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import lombok.Builder;

/** What the open windows of one player offer. A client may only follow a link of a page the server sent it. */
@SingleWriter
public final class DialogWindows {
    private final Map<HtmlActionScope, Window> windows = new EnumMap<>(HtmlActionScope.class);

    /** The NPC of the last followed link, for pages that answer without knowing who was asked. */
    private int lastNpcHandle;

    /** @param npcHandle 0 for a page of no NPC, whose links work at any distance */
    public void open(HtmlActionScope scope, int npcHandle, PageLinks links) {
        WorldPartition.assertOwner();
        windows.put(
                scope,
                Window.builder()
                        .npcHandle(npcHandle)
                        .npcId(templateOf(npcHandle))
                        .links(links)
                        .build());
    }

    public void close(HtmlActionScope scope) {
        WorldPartition.assertOwner();
        windows.remove(scope);
    }

    /** @return {@code null} when no open window offers the link */
    public FollowedLink follow(String link) {
        WorldPartition.assertOwner();
        for (HtmlActionScope scope : windows.keySet()) {
            final FollowedLink followed = follow(scope, link);
            if (followed != null) {
                return followed;
            }
        }
        return null;
    }

    /** @return {@code null} when the window is closed or does not offer the link */
    public FollowedLink follow(HtmlActionScope scope, String link) {
        WorldPartition.assertOwner();
        final Window window = windows.get(scope);
        final PageLinks.OfferedLink offered =
                (window == null) ? null : window.links().find(link);
        if (offered == null) {
            return null;
        }

        lastNpcHandle = window.npcHandle();
        final FollowedLink.FollowedLinkBuilder followed =
                FollowedLink.builder().action(offered.action()).input(offered.inputOf(link));
        if (window.npcHandle() != 0) {
            return followed.npcHandle(window.npcHandle()).npcId(window.npcId()).build();
        }

        // A page of no NPC may still name one in a link.
        final int npcHandle = DialogLinks.npcHandle(link);
        return followed.npcHandle(npcHandle).npcId(templateOf(npcHandle)).build();
    }

    /** A write of the community board, against the forms of the board page that is open. */
    public boolean admitsForm(String... tokens) {
        WorldPartition.assertOwner();
        final Window board = windows.get(HtmlActionScope.COMM_BOARD_HTML);
        return (board != null) && board.links().admitsForm(Arrays.asList(tokens));
    }

    public int getLastNpcHandle() {
        WorldPartition.assertOwner();
        return lastNpcHandle;
    }

    private static int templateOf(int npcHandle) {
        final WorldObject npc = World.findObject(npcHandle);
        return ((npc != null) && npc.isNpc()) ? npc.getId() : 0;
    }

    @Builder(toBuilder = true)
    private record Window(int npcHandle, int npcId, PageLinks links) {}
}
