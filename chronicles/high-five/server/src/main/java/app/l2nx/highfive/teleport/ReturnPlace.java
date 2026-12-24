/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;

/**
 * Where a character goes back to from a place it cannot stay in: the arena of a contest, a dungeon it leaves the game in.
 * A save stores it as the place of the character, so the next login begins there, also after a crash.
 */
public final class ReturnPlace {
    private static final ComponentKey<Place> PLACE = ComponentKey.of(Place.class);

    private ReturnPlace() {}

    public static void set(Player player, ILocational place) {
        PLACE.attach(player, new Place(place.getX(), place.getY(), place.getZ()));
    }

    /** @return {@code null} without one; it is used up */
    public static Location take(Player player) {
        final Place place = PLACE.get(player);
        PLACE.detach(player);
        return place == null ? null : place.toLocation();
    }

    /** @param standsAt what is stored of a player who has no place to go back to */
    public static ILocational toSave(Player player, ILocational standsAt) {
        final Place place = PLACE.get(player);
        return place == null ? standsAt : place.toLocation();
    }

    private record Place(int x, int y, int z) {
        Location toLocation() {
            return new Location(x, y, z);
        }
    }
}
