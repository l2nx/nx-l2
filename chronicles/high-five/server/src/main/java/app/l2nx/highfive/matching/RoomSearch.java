/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import java.util.function.Predicate;

/**
 * Which rooms a player looks for.
 *
 * @param region {@link #EVERYWHERE}, {@link #HERE} or the number of one
 * @param everyLevel also those the player has not the level for
 */
public record RoomSearch(int region, boolean everyLevel) {
    public static final int EVERYWHERE = -1;
    public static final int HERE = -2;

    public static final RoomSearch ALL = new RoomSearch(EVERYWHERE, true);

    public Predicate<MatchingRoom> by(Player player) {
        final int wanted = region == HERE ? MapRegionData.getInstance().getBBs(player) : region;
        return room ->
                (everyLevel || room.settings().fits(player.getLevel())) && ((wanted <= 0) || (wanted == room.region()));
    }
}
