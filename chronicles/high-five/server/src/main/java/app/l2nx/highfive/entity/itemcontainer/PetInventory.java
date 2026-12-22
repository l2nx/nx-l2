/*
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
package app.l2nx.highfive.entity.itemcontainer;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInventoryUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@SingleWriter
public class PetInventory extends Inventory {
    private final Pet owner;

    public PetInventory(Pet owner) {
        this.owner = owner;
    }

    @Override
    public Pet getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    /** The items belong to the pet's master, so they are stored under the master's id. */
    @Override
    public int getOwnerId() {
        WorldPartition.assertOwner();
        final Player master = owner.getOwner();
        return master == null ? 0 : master.getObjectId();
    }

    // The pet items are its master's: the master's save writes their rows.
    @Override
    protected ItemHolding holder() {
        return owner.getOwner().getItemHolding();
    }

    @Override
    protected void refreshWeight() {
        super.refreshWeight();
        owner.updateAndBroadcastStatus();
    }

    public boolean validateCapacity(Item item) {
        WorldPartition.assertOwner();
        int slots = 0;
        if ((!item.isStackable() || (getItemByItemId(item.getId()) == null))
                && !item.getTemplate().hasExImmediateEffect()) {
            slots++;
        }

        return validateCapacity(slots);
    }

    @Override
    public boolean validateCapacity(long slots) {
        WorldPartition.assertOwner();
        return (liveItems().size() + slots) <= owner.getInventoryLimit();
    }

    @Override
    public boolean validateWeight(long weight) {
        WorldPartition.assertOwner();
        return (totalWeight + weight) <= owner.getMaxLoad();
    }

    @Override
    protected ItemLocation getBaseLocation() {
        return ItemLocation.PET;
    }

    @Override
    protected ItemLocation getEquipLocation() {
        return ItemLocation.PET_EQUIP;
    }

    @Override
    public void restore() {
        WorldPartition.assertOwner();
        restoreKept(owner.getOwner().takePetItems());

        try (Snapshot<Item> items = ScratchBuffers.snapshot(liveItems())) {
            for (Item item : items) {
                if (item.isEquipped() && !item.getTemplate().checkCondition(owner, owner, false)) {
                    unEquipItemInSlot(item.getLocationSlot());
                }
            }
        }
    }

    /**
     * The pet items of a master who is loaded. A pet that died before the master left still lies in the world with them:
     * then they stay there, for a second object of each would be a second item.
     */
    public static void restoreFor(Player master, List<ItemEntity> stored) {
        WorldPartition.assertOwner();
        final List<Item> items = new ArrayList<>();
        final Pet waiting = World.getPet(master.getObjectId());
        if (waiting != null) {
            waiting.getInventory().collectItemsIncludingPending(items, _ -> true);
            items.forEach(Item::forgetOwnerObject);
        } else {
            for (ItemEntity row : stored) {
                final Item item = Item.restoreStored(master.getObjectId(), row);
                if (item != null) {
                    items.add(item);
                }
            }
            master.keepPetItems(items);
        }
        items.forEach(item -> item.setHolder(master.getItemHolding()));
        master.setPetInvItems(!items.isEmpty());
        giveWithoutControlItem(master);
    }

    /**
     * A master without a control item could not call a pet that brings its items back, so they go to its bag. Adena that
     * does not fit waits on.
     */
    public static void giveWithoutControlItem(Player master) {
        WorldPartition.assertOwner();
        final List<Item> items = master.takePetItems();
        if (items.isEmpty()) {
            return;
        }
        if (hasControlItem(master)) {
            master.keepPetItems(items);
            return;
        }

        final List<Item> left = new ArrayList<>();
        for (Item item : items) {
            if ((item.getId() == ADENA_ID) && !master.getInventory().hasRoomForAdena(item.getCount())) {
                left.add(item);
                continue;
            }
            World.addObject(item);
            master.getInventory().addItem(ItemProcessType.TRANSFER, item, master, null);
        }
        master.keepPetItems(left);
        master.setPetInvItems(!left.isEmpty());
    }

    // Some items of the type call no pet: they have no pet data.
    private static boolean hasControlItem(Player master) {
        return Stream.of(master.getInventory(), master.getWarehouse(), master.getFreight())
                .flatMap(container -> container.getItems().stream())
                .anyMatch(item -> item.getTemplate().isPetItem()
                        && (PetDataTable.getInstance().getPetDataByItemId(item.getId()) != null));
    }

    /** The pet leaves: its master keeps the items for the next summon. */
    @Override
    public void deleteMe() {
        WorldPartition.assertOwner();
        final List<Item> items = new ArrayList<>();
        collectItemsIncludingPending(items, _ -> true);
        owner.getOwner().keepPetItems(items);
        discard();
    }

    /** @return {@code null} when it is done */
    public Refusal takeFromMaster(Item item, long count) {
        WorldPartition.assertOwner();
        final Player master = owner.getOwner();
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.TRANSFER,
                List.of(Transfer.of(item, count, master.getInventory(), this)),
                master,
                owner);
        if (refusal == null) {
            final Item held = item.isStackable() ? getItemByItemIdIncludingPending(item.getId()) : item;
            final PetInventoryUpdate update = new PetInventoryUpdate();
            if (held.getCount() > count) {
                update.addModifiedItem(held);
            } else {
                update.addNewItem(held);
            }
            master.sendPacket(update);
        }
        return refusal;
    }

    /** @return {@code null} when it is done */
    public Refusal giveToMaster(Item item, long count) {
        WorldPartition.assertOwner();
        final Player master = owner.getOwner();
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.TRANSFER,
                List.of(Transfer.of(item, count, this, master.getInventory())),
                master,
                owner);
        if (refusal == null) {
            final PetInventoryUpdate update = new PetInventoryUpdate();
            if (holds(item)) {
                update.addModifiedItem(item);
            } else {
                update.addRemovedItem(item);
            }
            master.sendPacket(update);
        }
        return refusal;
    }

    /** The pet is gone after this, so its master gets everything, also above the slots, and of its adena what fits. */
    public void transferItemsToOwner() {
        WorldPartition.assertOwner();
        final Player master = owner.getOwner();
        final PlayerInventory bag = master.getInventory();
        final List<Item> items = new ArrayList<>();
        // What another delivery is still being written for would otherwise be lost with the pet.
        collectItemsIncludingPending(items, _ -> true);
        for (Item item : items) {
            if ((item.getId() != ADENA_ID) || bag.hasRoomForAdena(item.getCount())) {
                moveTo(bag, item, master);
                continue;
            }

            master.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
            final long fits = bag.adenaRoom();
            if (fits > 0) {
                giveToMaster(item, fits);
            }
        }
    }

    private void moveTo(PlayerInventory bag, Item item, Player master) {
        final long count = item.getCount();
        // Not as itself: with a row of its own it would lie next to a stack another delivery is still bringing. One
        // that waits for that delivery cannot be destroyed, and has no row yet.
        if (item.isStackable() && (destroyItem(ItemProcessType.TRANSFER, item, master, owner) != null)) {
            bag.addItem(ItemProcessType.TRANSFER, item.getId(), count, master, owner);
            return;
        }

        removeItem(item);
        bag.addItem(ItemProcessType.TRANSFER, item, master, owner);
    }
}
