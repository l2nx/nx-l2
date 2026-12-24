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

/** How many things of players lie in the world: of each character, loaded or not, and in each place. */
@SingleWriter
public final class LyingItems {
    private static final Object2IntOpenHashMap<UUID> BY_CHARACTER = new Object2IntOpenHashMap<>();
    private static final Object2IntOpenHashMap<Place> BY_PLACE = new Object2IntOpenHashMap<>();

    private LyingItems() {}

    /** Rooms of an instance share the regions of the world. */
    record Place(WorldRegion region, int instanceId) {}

    /** @param characterId {@code null} when nobody knows any more whose it was */
    static void add(UUID characterId, Place place) {
        if (characterId != null) {
            BY_CHARACTER.addTo(characterId, 1);
        }
        BY_PLACE.addTo(place, 1);
    }

    /** @param characterId as in {@link #add} */
    static void remove(UUID characterId, Place place) {
        if (characterId != null) {
            takeOne(BY_CHARACTER, characterId);
        }
        takeOne(BY_PLACE, place);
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

    /** For tests, with {@link LiveItems#forgetAll}. */
    static void forgetAll() {
        BY_CHARACTER.clear();
        BY_PLACE.clear();
    }
}
