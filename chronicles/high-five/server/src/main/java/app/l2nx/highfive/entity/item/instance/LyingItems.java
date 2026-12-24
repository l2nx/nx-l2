/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.UUID;

/** How many things lie in the world: of players by who laid them down, loaded or not, and by the place, and of the monsters. */
@SingleWriter
public final class LyingItems {
    private static final Object2IntOpenHashMap<UUID> BY_CHARACTER = new Object2IntOpenHashMap<>();
    private static final Object2IntOpenHashMap<Place> BY_PLACE = new Object2IntOpenHashMap<>();
    private static int ofPlayers;
    private static int ofMonsters;

    private LyingItems() {}

    /** Rooms of an instance share the regions of the world. */
    record Place(WorldRegion region, int instanceId) {}

    /** @param characterId {@code null} for a monster, whose things count towards no limit */
    static void add(UUID characterId, Place place) {
        if (characterId == null) {
            ofMonsters++;
        } else {
            ofPlayers++;
            BY_CHARACTER.addTo(characterId, 1);
            BY_PLACE.addTo(place, 1);
        }
    }

    /** @param characterId as in {@link #add} */
    static void remove(UUID characterId, Place place) {
        if (characterId == null) {
            ofMonsters--;
        } else {
            ofPlayers--;
            takeOne(BY_CHARACTER, characterId);
            takeOne(BY_PLACE, place);
        }
    }

    private static <T> void takeOne(Object2IntOpenHashMap<T> counts, T of) {
        if (counts.addTo(of, -1) == 1) {
            counts.removeInt(of);
        }
    }

    public static int of(UUID characterId) {
        WorldPartition.assertOwner();
        return BY_CHARACTER.getInt(characterId);
    }

    /** @param region {@code null} for one that nothing has been in yet */
    public static int at(WorldRegion region, int instanceId) {
        WorldPartition.assertOwner();
        return region == null ? 0 : BY_PLACE.getInt(new Place(region, instanceId));
    }

    public static int ofPlayers() {
        WorldPartition.assertOwner();
        return ofPlayers;
    }

    public static int ofMonsters() {
        WorldPartition.assertOwner();
        return ofMonsters;
    }

    /** For tests, with {@link LiveItems#forgetAll}. */
    static void forgetAll() {
        BY_CHARACTER.clear();
        BY_PLACE.clear();
        ofPlayers = 0;
        ofMonsters = 0;
    }
}
