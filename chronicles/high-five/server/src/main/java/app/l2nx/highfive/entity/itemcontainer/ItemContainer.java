/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.itemcontainer;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.value.PendingItems;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.AwaitedStacks;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectCollections;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * Items keyed by object id in insertion order, the order the client lists them in. Walks that call out run over a copy.
 *
 * <p>A pending item ({@link Item#isPending()}) does not exist for gameplay: lookups, lists, counts and the adena
 * balance leave it out and mutators refuse it. The {@code ...IncludingPending} accessors, stackable merges, size and
 * weight see it; saves skip it, as writing the pre-commit memory would undo the commit.
 * @author Advi
 */
@Slf4j
@SingleWriter
public abstract class ItemContainer {
    private static final Predicate<Item> NOTHING_PENDING = _ -> false;

    // An item's object id never changes while it sits in a container: only airships and monsters refresh theirs.
    private final Int2ObjectLinkedOpenHashMap<Item> byObjectId = new Int2ObjectLinkedOpenHashMap<>();
    private final ObjectCollection<Item> liveItems = ObjectCollections.unmodifiable(byObjectId.values());

    protected ItemContainer() {}

    protected abstract Creature getOwner();

    protected abstract ItemLocation getBaseLocation();

    /** The loaded character whose save writes the rows of this container; {@code null} for rows written at once. */
    protected ItemHolding holder() {
        return null;
    }

    /** For walks that call nothing able to add or remove an item; any other walk leases a snapshot of it. */
    protected final ObjectCollection<Item> liveItems() {
        return liveItems;
    }

    /** {@link #liveItems()} less the pending items, under the same walk rule. */
    protected final Iterable<Item> freeItems() {
        final Predicate<Item> pending = pending();
        return pending == NOTHING_PENDING ? liveItems : items(_ -> true, pending);
    }

    /**
     * As {@link #freeItems()}, limited to what {@code filter} accepts; it runs first, the pending check costs two
     * lookups.
     */
    protected final Iterable<Item> freeItems(Predicate<? super Item> filter) {
        return items(filter, pending());
    }

    // Registries are read once per walk: while no transaction holds an item, no walk pays the per-item pending check.
    private static Predicate<Item> pending() {
        final PendingItems pending = WorldPartition.pendingItems();
        final AwaitedStacks awaited = WorldPartition.awaitedStacks();
        return pending.isEmpty() && awaited.isEmpty() ? NOTHING_PENDING : item -> item.isPending(pending, awaited);
    }

    private Iterable<Item> items(Predicate<? super Item> filter, Predicate<Item> pending) {
        return () -> new FilteredItems(liveItems.iterator(), filter, pending);
    }

    public String getName() {
        WorldPartition.assertOwner();
        return "ItemContainer";
    }

    public int getOwnerId() {
        WorldPartition.assertOwner();
        final Creature owner = getOwner();
        return owner == null ? 0 : owner.getObjectId();
    }

    public int getSize() {
        WorldPartition.assertOwner();
        return byObjectId.size();
    }

    public List<Item> getItems() {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>(byObjectId.size());
        for (Item item : freeItems()) {
            result.add(item);
        }

        return result.isEmpty() ? ObjectLists.emptyList() : ObjectLists.unmodifiable(result);
    }

    public void collectItems(List<? super Item> into, Predicate<Item> filter) {
        WorldPartition.assertOwner();
        collect(into, filter, false);
    }

    public void collectItemsIncludingPending(List<? super Item> into, Predicate<Item> filter) {
        WorldPartition.assertOwner();
        collect(into, filter, true);
    }

    private void collect(List<? super Item> into, Predicate<Item> filter, boolean includePending) {
        final Predicate<Item> pending = includePending ? NOTHING_PENDING : pending();
        // The filter is the caller's code and may add or remove an item, so it runs over a copy.
        try (Snapshot<Item> snapshot = ScratchBuffers.snapshot(byObjectId.values())) {
            for (Item item : snapshot) {
                if (filter.test(item) && !pending.test(item)) {
                    into.add(item);
                }
            }
        }
    }

    public Item getItemByItemId(int itemId) {
        WorldPartition.assertOwner();
        return findByItemId(itemId, null, false);
    }

    public Item getItemByItemIdIncludingPending(int itemId) {
        WorldPartition.assertOwner();
        return findByItemId(itemId, null, true);
    }

    public boolean haveItemForSelfResurrection() {
        WorldPartition.assertOwner();
        return freeItems(item -> item.getTemplate().isAllowSelfResurrection())
                .iterator()
                .hasNext();
    }

    public List<Item> getAllItemsByItemId(int itemId) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(item -> item.getId() == itemId)) {
            result.add(item);
        }

        return ObjectLists.unmodifiable(result);
    }

    public Item getItemByItemId(int itemId, Item itemToIgnore) {
        WorldPartition.assertOwner();
        return findByItemId(itemId, itemToIgnore, false);
    }

    private Item findByItemId(int itemId, Item itemToIgnore, boolean includePending) {
        final Predicate<Item> match = item -> (item.getId() == itemId) && !item.equals(itemToIgnore);
        final Iterator<Item> found =
                items(match, includePending ? NOTHING_PENDING : pending()).iterator();
        return found.hasNext() ? found.next() : null;
    }

    public Item getItemByObjectId(int objectId) {
        WorldPartition.assertOwner();
        return free(byObjectId.get(objectId));
    }

    public Item getItemIncludingPending(int objectId) {
        WorldPartition.assertOwner();
        return byObjectId.get(objectId);
    }

    protected static Item free(Item item) {
        return (item == null) || item.isPending() ? null : item;
    }

    /** @param enchantLevel -1 matches any enchant level */
    public long getInventoryItemCount(int itemId, int enchantLevel) {
        WorldPartition.assertOwner();
        return countItems(itemId, enchantLevel, true);
    }

    /** @param enchantLevel -1 matches any enchant level */
    public long getInventoryItemCount(int itemId, int enchantLevel, boolean includeEquipped) {
        WorldPartition.assertOwner();
        return countItems(itemId, enchantLevel, includeEquipped);
    }

    private long countItems(int itemId, int enchantLevel, boolean includeEquipped) {
        long count = 0;
        for (Item item : freeItems(item -> (item.getId() == itemId)
                && ((item.getEnchantLevel() == enchantLevel) || (enchantLevel < 0))
                && (includeEquipped || !item.isEquipped()))) {
            if (item.isStackable()) {
                return item.getCount();
            }

            count++;
        }

        return count;
    }

    /**
     * Plans an all-or-nothing take into {@code plan}, unequipped instances first; a negative {@code count} takes
     * everything. Returns the shortfall and leaves the plan untouched, {@code 0} once planned.
     */
    public long planTake(int itemId, long count, boolean includeEquipped, Reference2LongMap<Item> plan) {
        WorldPartition.assertOwner();
        long available = 0;
        for (Item item : freeItems(item -> (item.getId() == itemId) && (includeEquipped || !item.isEquipped()))) {
            available += item.getCount() - plan.getLong(item);
        }

        if ((count >= 0) && (available < count)) {
            return count - available;
        }

        final long left = planFrom(itemId, false, count < 0 ? available : count, plan);
        if (left > 0) {
            planFrom(itemId, true, left, plan);
        }

        return 0;
    }

    private long planFrom(int itemId, boolean equipped, long count, Reference2LongMap<Item> plan) {
        long left = count;
        for (Item item : freeItems(item -> (item.getId() == itemId) && (item.isEquipped() == equipped))) {
            if (left == 0) {
                break;
            }

            final long planned = plan.getLong(item);
            final long take = Math.min(left, item.getCount() - planned);
            if (take > 0) {
                plan.put(item, planned + take);
                left -= take;
            }
        }

        return left;
    }

    public Item addItem(ItemProcessType process, Item item, Player actor, Object reference) {
        WorldPartition.assertOwner();
        joinMove();
        Item newItem = item;
        final Item olditem = findByItemId(newItem.getId(), null, true);

        if ((olditem != null) && olditem.isStackable()) {
            final long count = newItem.getCount();
            olditem.changeCount(process, count, actor, reference);

            ItemManager.destroyItem(process, newItem, actor, reference);
            newItem = olditem;
        } else {
            newItem.setOwnerId(process, getOwnerId(), actor, reference);
            newItem.setItemLocation(getBaseLocation());

            addItem(newItem);
        }

        newItem.saveUnheld();
        refreshWeight();
        return newItem;
    }

    /** @return {@code null} when nothing was added: a count below 1 must not eat up the stack, nor leave it with none */
    public Item addItem(ItemProcessType process, int itemId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        if (count < 1) {
            return null;
        }

        joinMove();
        Item item = findByItemId(itemId, null, true);

        if ((item != null) && item.isStackable()) {
            item.changeCount(process, count, actor, reference);
            item.saveUnheld();
        } else {
            for (int i = 0; i < count; i++) {
                final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
                if (template == null) {
                    log.warn("Invalid ItemId ({}) requested by {}", itemId, (actor != null ? actor : process));
                    return null;
                }

                item = ItemManager.createItem(process, itemId, template.isStackable() ? count : 1, actor, reference);
                item.setOwnerId(getOwnerId());
                item.setItemLocation(getBaseLocation());
                item.setEnchantLevel(template.getDefaultEnchantLevel());

                addItem(item);
                item.saveUnheld();

                // A stackable item holds the whole count in one instance.
                if (template.isStackable() || !GeneralConfig.MULTIPLE_ITEM_DROP) {
                    break;
                }
            }
        }

        refreshWeight();
        return item;
    }

    /**
     * The count is capped at the count present. Returns {@code null} when it is not positive, the container does not
     * hold the item, or the item is pending. The move commits whole: both holders and the rows of unheld containers in
     * one linked save.
     */
    public Item transferItem(
            ItemProcessType process,
            int objectId,
            long countValue,
            ItemContainer target,
            Player actor,
            Object reference) {
        WorldPartition.assertOwner();
        return WorldPartition.writeBehind()
                .move(() -> transfer(process, objectId, countValue, target, actor, reference));
    }

    private Item transfer(
            ItemProcessType process,
            int objectId,
            long countValue,
            ItemContainer target,
            Player actor,
            Object reference) {
        if ((target == null) || (countValue <= 0)) {
            return null;
        }

        final Item sourceitem = byObjectId.get(objectId);
        if ((sourceitem == null) || sourceitem.isPending()) {
            return null;
        }

        Item targetitem = sourceitem.isStackable() ? target.findByItemId(sourceitem.getId(), null, true) : null;

        final long count = Math.min(countValue, sourceitem.getCount());
        if ((sourceitem.getId() == Inventory.ADENA_ID) && !target.hasRoomForAdena(count)) {
            return null;
        }

        ItemHolding.link(holder(), target.holder());

        if ((sourceitem.getCount() == count) && (targetitem == null) && !sourceitem.isStackable()) {
            removeItem(sourceitem);
            target.addItem(process, sourceitem, actor, reference);
            targetitem = sourceitem;
        } else {
            // The target first: what does not arrive must not have left.
            if (targetitem != null) {
                targetitem.changeCount(process, count, actor, reference);
            } else {
                targetitem = target.addItem(process, sourceitem.getId(), count, actor, reference);
                if (targetitem == null) {
                    return null;
                }
            }

            if (sourceitem.getCount() > count) {
                sourceitem.changeCount(process, -count, actor, reference);
            } else {
                removeItem(sourceitem);
                ItemManager.destroyItem(process, sourceitem, actor, reference);
            }
        }

        sourceitem.saveUnheld();
        if (targetitem != sourceitem) {
            targetitem.saveUnheld();
        }

        refreshWeight();
        target.refreshWeight();
        return targetitem;
    }

    public Item destroyItem(ItemProcessType process, Item item, Player actor, Object reference) {
        WorldPartition.assertOwner();
        return destroyItem(process, item, item.getCount(), actor, reference);
    }

    /**
     * @return {@code null} when the count is not positive, the container holds fewer than {@code count} or no longer
     *     holds the item, or the item is pending
     */
    public Item destroyItem(ItemProcessType process, Item item, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        // Checked before removeItem, whose overrides clean up the owner's state before removing.
        if ((count <= 0) || !byObjectId.containsKey(item.getObjectId()) || item.isPending()) {
            return null;
        }

        if (item.getCount() < count) {
            return null;
        }

        joinMove();
        if (item.getCount() > count) {
            item.changeCount(process, -count, actor, reference);
            item.saveUnheld();
            refreshWeight();
            return item;
        }

        removeItem(item);
        ItemManager.destroyItem(process, item, actor, reference);
        refreshWeight();
        item.stopAllTasks();
        return item;
    }

    public Item destroyItem(ItemProcessType process, int objectId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = byObjectId.get(objectId);
        return item == null ? null : destroyItem(process, item, count, actor, reference);
    }

    public Item destroyItemByItemId(ItemProcessType process, int itemId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = findByItemId(itemId, null, false);
        return item == null ? null : destroyItem(process, item, count, actor, reference);
    }

    public void destroyAllItems(ItemProcessType process, Player actor, Object reference) {
        WorldPartition.assertOwner();
        try (Snapshot<Item> snapshot = ScratchBuffers.snapshot(byObjectId.values())) {
            for (Item item : snapshot) {
                destroyItem(process, item, actor, reference);
            }
        }
    }

    public long getAdena() {
        WorldPartition.assertOwner();
        final Item adena = findByItemId(Inventory.ADENA_ID, null, false);
        return adena == null ? 0 : adena.getCount();
    }

    /** A stack of adena ends at the limit, and what is added above it is lost: whoever pays asks first. */
    public boolean hasRoomForAdena(long count) {
        WorldPartition.assertOwner();
        return count <= adenaRoom();
    }

    /** @return how much adena still fits, never negative */
    public long adenaRoom() {
        WorldPartition.assertOwner();
        final Item held = findByItemId(Inventory.ADENA_ID, null, true);
        return Math.max(0, PlayerConfig.MAX_ADENA - (held == null ? 0 : held.getCount()));
    }

    /** Adds an item built from a row a committed value transaction stored; nothing is written. */
    public void addCommitted(Item item) {
        WorldPartition.assertOwner();
        World.addObject(item);
        addItem(item);
        item.giveSkillsToOwner();
        refreshWeight();
    }

    /**
     * Memory-side count change of a committed row, nothing written; {@code false} when the item is absent or nothing
     * would be left.
     */
    public boolean changeCommitted(Item item, long delta) {
        WorldPartition.assertOwner();
        if (!byObjectId.containsKey(item.getObjectId()) || ((item.getCount() + delta) <= 0)) {
            return false;
        }

        item.changeCount(ItemProcessType.TRANSFER, delta, null, null);
        refreshWeight();
        return true;
    }

    /**
     * Memory-side removal after a committed transaction moved or deleted the row, nothing written; {@code false} when
     * the item is absent.
     */
    public boolean removeCommitted(Item item) {
        WorldPartition.assertOwner();
        if (!byObjectId.containsKey(item.getObjectId())) {
            return false;
        }

        removeItem(item);
        item.removeSkillsFromOwner();
        item.stopAllTasks();
        World.removeObject(item);
        IdManager.getInstance().releaseId(item.getObjectId());
        refreshWeight();
        return true;
    }

    protected void addItem(Item item) {
        byObjectId.put(item.getObjectId(), item);
        item.setHolder(holder());
    }

    // Inside a move, the holder of every container it changes commits with the rest of the move.
    private void joinMove() {
        final ItemHolding holder = holder();
        if ((holder != null) && WorldPartition.writeBehind().isMoving()) {
            ItemHolding.link(holder, null);
        }
    }

    protected boolean removeItem(Item item) {
        return byObjectId.remove(item.getObjectId()) != null;
    }

    protected final boolean holds(Item item) {
        return byObjectId.containsKey(item.getObjectId());
    }

    protected void clearItems() {
        byObjectId.clear();
    }

    protected void refreshWeight() {}

    public void deleteMe() {
        WorldPartition.assertOwner();
        try (Snapshot<Item> snapshot = ScratchBuffers.snapshot(byObjectId.values())) {
            final boolean owned = getOwner() != null;
            for (Item item : snapshot) {
                if (owned) {
                    item.saveUnheld();
                }
                item.stopAllTasks();
                World.removeObject(item);
            }
        }

        clearItems();
    }

    public void discard() {
        WorldPartition.assertOwner();
        try (Snapshot<Item> snapshot = ScratchBuffers.snapshot(byObjectId.values())) {
            for (Item item : snapshot) {
                item.stopAllTasks();
                World.removeObject(item);
            }
        }

        clearItems();
    }

    public void restore() {
        WorldPartition.assertOwner();
        restore(ItemManager.getInstance().findStored(getOwnerId(), List.of(getBaseLocation())));
    }

    public void restore(List<ItemEntity> stored) {
        WorldPartition.assertOwner();
        for (ItemEntity row : stored) {
            restoreItem(Item.restoreStored(getOwnerId(), row));
        }

        refreshWeight();
    }

    private void restoreItem(Item item) {
        if (item == null) {
            return;
        }

        World.addObject(item);
        // A stored stack merged into another one is destroyed: the holder's save deletes its row.
        item.setHolder(holder());

        final Player owner = getOwner() != null ? getOwner().controller() : null;

        if (item.isStackable() && (findByItemId(item.getId(), null, true) != null)) {
            addItem(ItemProcessType.RESTORE, item, owner, null);
        } else {
            addItem(item);
        }
    }

    public boolean validateCapacity(long slots) {
        WorldPartition.assertOwner();
        return true;
    }

    /**
     * @param slots how many more are taken, negative when some get free
     * @param questSlots the same for quest items, which a player counts apart
     */
    public boolean hasSlots(long slots, long questSlots) {
        WorldPartition.assertOwner();
        final long taken = slots + questSlots;
        return (taken <= 0) || validateCapacity(taken);
    }

    public boolean validateWeight(long weight) {
        WorldPartition.assertOwner();
        return true;
    }

    private static final class FilteredItems implements Iterator<Item> {
        private final Iterator<Item> items;
        private final Predicate<? super Item> filter;
        private final Predicate<Item> pending;
        private Item next;

        FilteredItems(Iterator<Item> items, Predicate<? super Item> filter, Predicate<Item> pending) {
            this.items = items;
            this.filter = filter;
            this.pending = pending;
        }

        @Override
        public boolean hasNext() {
            while ((next == null) && items.hasNext()) {
                final Item item = items.next();
                if (filter.test(item) && !pending.test(item)) {
                    next = item;
                }
            }

            return next != null;
        }

        @Override
        public Item next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }

            final Item item = next;
            next = null;
            return item;
        }
    }
}
