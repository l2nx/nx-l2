/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The multisell window of a player: the server exchanges only what the open list offers. */
public final class MultisellWindows {
    private static final ComponentKey<MultisellWindow> MULTISELL_WINDOW = ComponentKey.of(MultisellWindow.class);

    private MultisellWindows() {}

    public static void open(Player player, PreparedListContainer list) {
        MULTISELL_WINDOW.attach(player, new MultisellWindow(list));
    }

    /** @return {@code null} when the window is closed */
    public static PreparedListContainer listOf(Player player) {
        final MultisellWindow window = MULTISELL_WINDOW.get(player);
        return window == null ? null : window.getList();
    }

    /** @return the NPC that opened the window; {@code null} when it left the world, or no NPC opened it */
    public static Npc npcOf(Player player) {
        final MultisellWindow window = MULTISELL_WINDOW.get(player);
        return (window != null) && (World.findObject(window.getList().getNpcObjectId()) instanceof Npc npc)
                ? npc
                : null;
    }

    public static void close(Player player) {
        MULTISELL_WINDOW.detach(player);
    }

    /** The multisell list a player looks at, prepared for the player when it was opened. */
    @Getter
    @RequiredArgsConstructor
    private static final class MultisellWindow {
        private final PreparedListContainer list;
    }
}
