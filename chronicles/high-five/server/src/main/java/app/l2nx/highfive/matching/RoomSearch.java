/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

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
        return by(player, MatchingRoom::settings, MatchingRoom::region);
    }

    public Predicate<ChannelRoom> channelsBy(Player player) {
        return by(player, ChannelRoom::settings, ChannelRoom::region);
    }

    private <R> Predicate<R> by(Player player, Function<R, RoomSettings> settings, ToIntFunction<R> place) {
        final int wanted = region == HERE ? MapRegionData.getInstance().getBBs(player) : region;
        return room -> (everyLevel || settings.apply(room).fits(player.getLevel()))
                && ((wanted <= 0) || (wanted == place.applyAsInt(room)));
    }
}
