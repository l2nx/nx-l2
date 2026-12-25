/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A player has opened an item by the link of its own page. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class ItemOpened {
    private static final int NO_NPC = 0;

    private final Player player;
    private final ScriptPages pages;

    public Player player() {
        return player;
    }

    public void open(String page) {
        pages.open(player, NO_NPC, page, Map.of());
    }
}
