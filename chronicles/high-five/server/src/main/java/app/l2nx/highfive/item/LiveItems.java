/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import java.util.function.Predicate;

/**
 * Every item in memory by its handle, wherever it is: in a bag, a warehouse, a refund, an auction or on the ground, where
 * the world has a {@link GroundItem} under the same handle.
 */
@SingleWriter
public final class LiveItems {
    // 10,000 players with 300 items each: a rehash of that many inside a pass would stop the world for tens of
    // milliseconds, and the map never shrinks below this size.
    private static final int EXPECTED = 3_000_000;

    private static final Int2ObjectOpenHashMap<Item> BY_HANDLE = new Int2ObjectOpenHashMap<>(EXPECTED);

    private LiveItems() {}

    /** Another item that has the handle already keeps it. */
    public static void add(Item item) {
        WorldPartition.assertOwner();
        BY_HANDLE.putIfAbsent(item.getObjectId(), item);
    }

    /** Only this very item, not another one that has its handle by now. */
    public static void remove(Item item) {
        WorldPartition.assertOwner();
        if (BY_HANDLE.get(item.getObjectId()) == item) {
            BY_HANDLE.remove(item.getObjectId());
        }
    }

    /** @return {@code null} when no item has the handle */
    public static Item find(int handle) {
        WorldPartition.assertOwner();
        return BY_HANDLE.get(handle);
    }

    public static List<Item> all(Predicate<Item> filter) {
        WorldPartition.assertOwner();
        return BY_HANDLE.values().stream().filter(filter).toList();
    }

    public static int size() {
        WorldPartition.assertOwner();
        return BY_HANDLE.size();
    }
}
