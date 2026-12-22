/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import app.l2nx.highfive.shop.model.MultisellWindow;

/** The multisell window of a player: the server exchanges only what the open list offers. */
public final class MultisellWindows {
    private MultisellWindows() {}

    public static void open(Player player, PreparedListContainer list) {
        MultisellWindow.KEY.attach(player, new MultisellWindow(list));
    }

    /** @return {@code null} when the window is closed */
    public static PreparedListContainer listOf(Player player) {
        final MultisellWindow window = MultisellWindow.KEY.get(player);
        return window == null ? null : window.getList();
    }

    /** @return the NPC that opened the window; {@code null} when it left the world, or no NPC opened it */
    public static Npc npcOf(Player player) {
        final MultisellWindow window = MultisellWindow.KEY.get(player);
        return (window != null) && (World.findObject(window.getList().getNpcObjectId()) instanceof Npc npc)
                ? npc
                : null;
    }

    public static void close(Player player) {
        MultisellWindow.KEY.detach(player);
    }
}
