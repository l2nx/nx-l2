/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.ItemLifeTimeTaskManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;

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
    private static final Int2ObjectOpenHashMap<ObjectArrayList<Item>> BY_TEMPLATE = new Int2ObjectOpenHashMap<>();

    private LiveItems() {}

    /** Another item that has the handle already keeps it. */
    public static void add(Item item) {
        WorldPartition.assertOwner();
        if (BY_HANDLE.putIfAbsent(item.getObjectId(), item) == null) {
            final ObjectArrayList<Item> sameTemplate =
                    BY_TEMPLATE.computeIfAbsent(item.getId(), _ -> new ObjectArrayList<>());
            item.indexInTemplate = sameTemplate.size();
            sameTemplate.add(item);
        }
    }

    /** Only this very item, not another one that has its handle by now. */
    public static void remove(Item item) {
        WorldPartition.assertOwner();
        if (item.isTimeLimitedItem()) {
            ItemLifeTimeTaskManager.getInstance().remove(item);
        }
        if (BY_HANDLE.get(item.getObjectId()) == item) {
            BY_HANDLE.remove(item.getObjectId());
            // The last one takes its place.
            final ObjectArrayList<Item> sameTemplate = BY_TEMPLATE.get(item.getId());
            final Item last = sameTemplate.removeLast();
            if (last != item) {
                sameTemplate.set(item.indexInTemplate, last);
                last.indexInTemplate = item.indexInTemplate;
            }
        }
    }

    /** @return {@code null} when no item has the handle */
    public static Item find(int handle) {
        WorldPartition.assertOwner();
        return BY_HANDLE.get(handle);
    }

    /** All of a template, without a walk through the millions of others. */
    public static List<Item> of(int itemId) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> sameTemplate = BY_TEMPLATE.get(itemId);
        return sameTemplate == null ? List.of() : List.copyOf(sameTemplate);
    }

    /** For tests: the next one gives the same handles again. */
    public static void forgetAll() {
        WorldPartition.assertOwner();
        BY_HANDLE.clear();
        BY_TEMPLATE.clear();
        LyingItems.forgetAll();
    }

    public static int size() {
        WorldPartition.assertOwner();
        return BY_HANDLE.size();
    }
}
