/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.view.MapShown;

/** The map of the client, which shows the period of the Seven Signs. */
public final class WorldMap {
    private static final int WORLD_MAP_ITEM = 1665;
    private static final int LAST_OPEN = -1;

    private WorldMap() {}

    public static void open(Player player) {
        open(player, WORLD_MAP_ITEM);
    }

    public static void openLast(Player player) {
        open(player, LAST_OPEN);
    }

    /** @param map the item of the map */
    public static void open(Player player, int map) {
        player.tell(MapShown.builder()
                .map(map)
                .sevenSignsPeriod(SevenSigns.getInstance().getCurrentPeriod())
                .build());
    }
}
