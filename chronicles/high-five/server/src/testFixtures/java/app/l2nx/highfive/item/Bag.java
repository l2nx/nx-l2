/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import java.util.Map;
import java.util.TreeMap;

/** The items of the one player of a test, without an inventory behind them. */
public final class Bag extends Items {
    private final Map<Integer, Long> counts = new TreeMap<>();

    public Bag with(int itemId, long count) {
        counts.merge(itemId, count, Long::sum);
        return this;
    }

    public Map<Integer, Long> content() {
        return Map.copyOf(counts);
    }

    @Override
    public long count(Player player, int itemId) {
        return counts.getOrDefault(itemId, 0L);
    }

    @Override
    public boolean has(Player player, int itemId) {
        return counts.containsKey(itemId);
    }

    @Override
    public boolean hasAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            if (!has(player, itemId)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean owns(Player player, int itemId) {
        return has(player, itemId);
    }

    @Override
    public Item give(Player player, int itemId, long count) {
        with(itemId, count);
        return null;
    }

    @Override
    public void giveQuestItem(Player player, int itemId, long count) {
        with(itemId, count);
    }

    @Override
    public boolean collect(Player player, Npc from, int itemId, int count, int limit) {
        counts.merge(itemId, (long) count, (had, more) -> Math.min(limit, had + more));
        return count(player, itemId) == limit;
    }

    @Override
    public boolean take(Player player, int itemId, long count) {
        final long left = count(player, itemId) - count;
        if (left < 0) {
            return false;
        }
        counts.put(itemId, left);
        counts.values().removeIf(rest -> rest == 0);
        return true;
    }

    @Override
    public void take(Player player, Item item) {
        take(player, item.getId(), 1);
    }

    @Override
    public void takeAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            counts.remove(itemId);
        }
    }
}
