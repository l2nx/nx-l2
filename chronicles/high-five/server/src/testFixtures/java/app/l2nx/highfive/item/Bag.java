/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.function.Supplier;

/** The items of the one player of a test, without an inventory behind them. */
public final class Bag extends Items {
    private final Map<Integer, Long> counts = new TreeMap<>();
    private final Map<Integer, Double> chances = new TreeMap<>();
    private final Map<Integer, Integer> enchantLevels = new TreeMap<>();
    private final List<Integer> used = new ArrayList<>();

    public Bag with(int itemId, long count) {
        counts.merge(itemId, count, Long::sum);
        return this;
    }

    public Map<Integer, Long> content() {
        return Map.copyOf(counts);
    }

    /** The chance the script gave the item with its last collect; {@code null} when it has collected none. */
    public Double chanceOf(int itemId) {
        return chances.get(itemId);
    }

    /** The level on the last one of this kind the script gave enchanted; {@code null} without one. */
    public Integer enchantLevelOf(int itemId) {
        return enchantLevels.get(itemId);
    }

    /** The items the script has used, in this order. */
    public List<Integer> used() {
        return List.copyOf(used);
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
    public boolean owns(Player player, int itemId) {
        return has(player, itemId);
    }

    @Override
    public Item give(Player player, int itemId, long count) {
        with(itemId, count);
        return mock(Item.class);
    }

    @Override
    public Item giveEnchanted(Player player, int itemId, int enchantLevel) {
        enchantLevels.put(itemId, enchantLevel);
        return give(player, itemId, 1);
    }

    @Override
    public void rewardAdena(Player player, long count) {
        with(Inventory.ADENA_ID, count);
    }

    /** Every chance comes true, with the most of it. */
    @Override
    public boolean collect(
            Player player, Npc from, int itemId, long min, long max, long limit, double chance, boolean withSound) {
        chances.put(itemId, chance);
        counts.merge(itemId, max, (had, more) -> limit > 0 ? Math.min(limit, had + more) : had + more);
        return (limit <= 0) || (count(player, itemId) >= limit);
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

    /** All of them or none. */
    @Override
    public boolean take(Player player, List<ItemHolder> cost) {
        if (cost.stream().anyMatch(item -> count(player, item.getId()) < item.getCount())) {
            return false;
        }
        cost.forEach(item -> take(player, item.getId(), item.getCount()));
        return true;
    }

    @Override
    public void take(Player player, Item item) {
        take(player, item.getId(), 1);
    }

    @Override
    public Exchanged exchange(Player player, List<ItemHolder> cost, List<ItemHolder> goods) {
        if (!holds(cost)) {
            return Exchanged.NOT_ENOUGH;
        }
        cost.forEach(item -> take(player, item.getId(), item.getCount()));
        goods.forEach(item -> give(player, item.getId(), item.getCount()));
        return Exchanged.DONE;
    }

    /** There is room for everything. */
    @Override
    public Draw exchangeForOneOf(
            Player player, List<ItemHolder> cost, Collection<Integer> possible, Supplier<OptionalInt> draw) {
        if (!holds(cost)) {
            return new Draw(Exchanged.NOT_ENOUGH, OptionalInt.empty());
        }
        final OptionalInt drawn = draw.get();
        exchange(player, cost, drawn.stream().mapToObj(id -> item(id, 1)).toList());
        return new Draw(Exchanged.DONE, drawn);
    }

    /** There is room for everything. */
    @Override
    public Exchanged exchangeForOneLotOf(
            Player player, List<ItemHolder> cost, Collection<ItemHolder> possible, Supplier<ItemHolder> draw) {
        return holds(cost) ? exchange(player, cost, List.of(draw.get())) : Exchanged.NOT_ENOUGH;
    }

    /** The item stays in the bag. */
    @Override
    public void use(Player player, int itemId) {
        if (has(player, itemId)) {
            used.add(itemId);
        }
    }

    private boolean holds(List<ItemHolder> items) {
        final Map<Integer, Long> needed = new TreeMap<>();
        items.forEach(item -> needed.merge(item.getId(), item.getCount(), Long::sum));
        return needed.entrySet().stream().allMatch(item -> counts.getOrDefault(item.getKey(), 0L) >= item.getValue());
    }

    @Override
    public void takeAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            counts.remove(itemId);
        }
    }
}
