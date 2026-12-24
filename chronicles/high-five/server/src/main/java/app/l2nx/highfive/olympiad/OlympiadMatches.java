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
package app.l2nx.highfive.olympiad;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** The match of the olympiad a player is drawn for, plays in or watches. */
public final class OlympiadMatches {
    public static final int NONE = -1;
    private static final int NO_SIDE = -1;
    private static final ComponentKey<Match> MATCH = ComponentKey.of(Match.class);
    private static final ComponentKey<CameFrom> CAME_FROM = ComponentKey.of(CameFrom.class);

    private OlympiadMatches() {}

    /** @param buffs how many the manager in the arena still gives */
    @Builder(toBuilder = true)
    private record Match(int id, int side, boolean inTheArena, boolean begun, int buffs) {}

    private record CameFrom(int x, int y, int z) {}

    /** Neither in the arena yet, nor one who fights: the player is drawn for the match or watches it. */
    public static void take(Player player, int id) {
        final Match match = MATCH.get(player);
        MATCH.attach(
                player,
                match == null
                        ? Match.builder().id(id).side(NO_SIDE).build()
                        : match.toBuilder().id(id).build());
    }

    public static void enterArena(Player player, int id, int side, int buffs) {
        MATCH.attach(
                player,
                Match.builder().id(id).side(side).inTheArena(true).buffs(buffs).build());
    }

    public static void begin(Player player) {
        MATCH.attach(player, MATCH.require(player).toBuilder().begun(true).build());
    }

    /** The blows are over, the player still stands in the arena. */
    public static void cease(Player player) {
        final Match match = MATCH.get(player);
        if (match != null) {
            MATCH.attach(player, match.toBuilder().begun(false).build());
        }
    }

    public static void leave(Player player) {
        MATCH.detach(player);
    }

    public static boolean isInArena(Player player) {
        final Match match = MATCH.get(player);
        return (match != null) && match.inTheArena();
    }

    public static boolean hasBegun(Player player) {
        final Match match = MATCH.get(player);
        return (match != null) && match.begun();
    }

    /** @return {@link #NONE} for who is in no match and watches none */
    public static int idOf(Player player) {
        final Match match = MATCH.get(player);
        return match == null ? NONE : match.id();
    }

    public static int sideOf(Player player) {
        final Match match = MATCH.get(player);
        return match == null ? NO_SIDE : match.side();
    }

    public static int buffsLeft(Player player) {
        final Match match = MATCH.get(player);
        return match == null ? 0 : match.buffs();
    }

    public static void useBuff(Player player) {
        final Match match = MATCH.require(player);
        MATCH.attach(player, match.toBuilder().buffs(match.buffs() - 1).build());
    }

    public static void keepPlaceBefore(Player player) {
        CAME_FROM.attach(player, new CameFrom(player.getX(), player.getY(), player.getZ()));
    }

    /** @return {@code null} for who was not taken to an arena; it is used up */
    public static @Nullable Location takePlaceBefore(Player player) {
        final CameFrom place = CAME_FROM.get(player);
        CAME_FROM.detach(player);
        return place == null ? null : new Location(place.x(), place.y(), place.z());
    }
}
