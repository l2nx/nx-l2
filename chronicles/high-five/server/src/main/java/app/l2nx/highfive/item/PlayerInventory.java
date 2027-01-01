/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import app.l2nx.highfive.mechanics.options.SkillTriggers;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.ArrayUtils;

@SingleWriter
public class PlayerInventory extends Inventory {

    private static final int SHOW_LATER_MS = 250;

    private final Player owner;

    private Item adenaInstance;

    private int questItemSize;

    // From the entry into the world on.
    private final WatchedBag watch;

    // What the change that is being settled has put on.
    private List<Item> justPutOn = List.of();

    // The next time the client gets all items, its window opens.
    private boolean opens;

    private int[] blockItems = null;

    /** -1 no block; 0 blocks the items in {@link #blockItems}; 1 allows only those items. */
    private int blockMode = -1;

    public PlayerInventory(Player owner) {
        this.owner = owner;
        watch = new WatchedBag(owner, () -> Replication.markChanged(owner, StateChange.INVENTORY));
    }

    @Override
    protected ItemHolding holder() {
        return owner.getItemHolding();
    }

    @Override
    public Player getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    public Item getAdenaInstance() {
        WorldPartition.assertOwner();
        return free(adenaInstance);
    }

    public Item getAdenaInstanceIncludingPending() {
        WorldPartition.assertOwner();
        return adenaInstance;
    }

    @Override
    protected ItemLocation getBaseLocation() {
        return ItemLocation.INVENTORY;
    }

    @Override
    protected ItemLocation getEquipLocation() {
        return ItemLocation.PAPERDOLL;
    }

    @Override
    public long getAdena() {
        WorldPartition.assertOwner();
        final Item adena = free(adenaInstance);
        return adena != null ? adena.getCount() : 0;
    }

    public long getAdenaIncludingPending() {
        WorldPartition.assertOwner();
        return adenaInstance != null ? adenaInstance.getCount() : 0;
    }

    @Override
    public long adenaRoom() {
        WorldPartition.assertOwner();
        return Math.max(0, GameSettings.ITEM.get().maxAdena() - getAdenaIncludingPending());
    }

    /**
     * @return read-only, in inventory order
     */
    public List<Item> getUniqueItems(boolean allowAdena, boolean allowAncientAdena, boolean onlyAvailable) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(item -> (allowAdena || (item.getId() != ADENA_ID))
                && (allowAncientAdena || (item.getId() != ANCIENT_ADENA_ID)))) {
            boolean isDuplicate = false;
            for (Item addedItem : result) {
                if (addedItem.getId() == item.getId()) {
                    isDuplicate = true;
                    break;
                }
            }

            if (!isDuplicate && (!onlyAvailable || item.isAvailable(owner, false, false))) {
                result.add(item);
            }
        }

        return ObjectLists.unmodifiable(result);
    }

    /**
     * @return read-only, in inventory order
     */
    public List<Item> getAllItemsByItemId(int itemId, boolean includeEquipped) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(item -> (itemId == item.getId()) && (includeEquipped || !item.isEquipped()))) {
            result.add(item);
        }

        return ObjectLists.unmodifiable(result);
    }

    /**
     * @return read-only, in inventory order
     */
    public List<Item> getAllItemsByItemId(int itemId, int enchantment, boolean includeEquipped) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(item -> (itemId == item.getId())
                && (item.getEnchantLevel() == enchantment)
                && (includeEquipped || !item.isEquipped()))) {
            result.add(item);
        }

        return ObjectLists.unmodifiable(result);
    }

    /**
     * @return the items available for a transaction, read-only, in inventory order
     */
    public List<Item> getAvailableItems(boolean allowAdena, boolean allowNonTradeable, boolean feightable) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(item ->
                item.isAvailable(owner, allowAdena, allowNonTradeable) && canManipulateWithItemId(item.getId()))) {
            if (feightable) {
                if ((item.getItemLocation() == ItemLocation.INVENTORY) && item.isFreightable()) {
                    result.add(item);
                }
                continue;
            }

            result.add(item);
        }

        return ObjectLists.unmodifiable(result);
    }

    public List<Item> getElementItems() {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> result = new ObjectArrayList<>();
        for (Item item : freeItems(Item::hasElementals)) {
            result.add(item);
        }

        return ObjectLists.unmodifiable(result);
    }

    @Override
    public Item addItem(ItemProcessType process, Item item, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item addedItem = super.addItem(process, item, actor, reference);
        if (addedItem != null) {
            if ((addedItem.getId() == ADENA_ID) && !addedItem.equals(adenaInstance)) {
                adenaInstance = addedItem;
            }

            if (actor != null) {
                tellOfReceipt(addedItem);
            }
        }

        return addedItem;
    }

    @Override
    public Item addItem(ItemProcessType process, int itemId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = super.addItem(process, itemId, count, actor, reference);
        if (item != null) {
            if ((item.getId() == ADENA_ID) && !item.equals(adenaInstance)) {
                adenaInstance = item;
            }

            if (actor != null) {
                tellOfReceipt(item);
            }
        }

        return item;
    }

    @Override
    public void addCommitted(Item item) {
        WorldPartition.assertOwner();
        super.addCommitted(item);
        tellOfReceipt(item);
    }

    private void tellOfReceipt(Item item) {
        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_ITEM_ADD, owner)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnPlayerItemAdd(owner, item), owner);
        }
    }

    @Override
    public Item transferItem(
            ItemProcessType process, int objectId, long count, ItemContainer target, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = super.transferItem(process, objectId, count, target, actor, reference);
        forgetGoneAdena();

        return item;
    }

    private void forgetGoneAdena() {
        if ((adenaInstance != null)
                && ((adenaInstance.getCount() <= 0) || (adenaInstance.getOwnerId() != getOwnerId()))) {
            adenaInstance = null;
        }
    }

    @Override
    public Item destroyItem(ItemProcessType process, Item item, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item destroyedItem = super.destroyItem(process, item, count, actor, reference);

        if ((adenaInstance != null) && (adenaInstance.getCount() <= 0)) {
            adenaInstance = null;
        }

        return destroyedItem;
    }

    @Override
    public Item dropItem(ItemProcessType process, int objectId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = super.dropItem(process, objectId, count, actor, reference);
        forgetGoneAdena();
        return item;
    }

    /** What is stored of the item changes: the client is told in the replication phase. */
    public void willDiffer(Item item) {
        WorldPartition.assertOwner();
        if (holds(item)) {
            watch.willDiffer(item);
        }
    }

    /** Puts the item where the client shows it already. */
    public void arrange(Item item, int slot) {
        WorldPartition.assertOwner();
        final boolean noted = watch.isNoted(item);
        item.setItemLocation(ItemLocation.INVENTORY, slot);
        if (!noted) {
            watch.forget(item);
        }
    }

    /** The entry into the world: the client gets all items at once, and from here on every change. */
    public void showFirst() {
        WorldPartition.assertOwner();
        watch.watch();
        tellNow();
    }

    /** The client gets all items in the replication phase; before the entry into the world, which shows them, nothing. */
    public void show(boolean opensWindow) {
        WorldPartition.assertOwner();
        if (watch.isWatched()) {
            opens |= opensWindow;
            watch.showAll();
        }
    }

    /** All items again once the client is done with a window whose end loses changes. */
    public void showLater() {
        WorldPartition.assertOwner();
        WorldPartition.loop().schedule(() -> show(false), SHOW_LATER_MS, TimeUnit.MILLISECONDS);
    }

    /** Ahead of a window that counts by what the client shows; else the replication phase tells it. */
    public void tellNow() {
        WorldPartition.assertOwner();
        if (watch.isWatched()) {
            Replication.sendInventory(owner);
        }
    }

    /** Tells the client what it does not show yet. */
    public void tellClient() {
        WorldPartition.assertOwner();
        // The changes ahead of the full list as well, which carries no load in High Five.
        watch.tell(
                this::getItemIncludingPending,
                changes -> owner.getPort().emit(new InventoryChanged(owner.getObjectId(), changes, totals())),
                () -> owner.getPort().emit(everything()));
        opens = false;
    }

    private InventoryShown everything() {
        final List<Item> items = new ArrayList<>();
        collectItemsIncludingPending(items, _ -> true);
        return new InventoryShown(
                owner.getObjectId(), items.stream().map(ItemViews::of).toList(), totals(), opens, block());
    }

    private InventoryTotals totals() {
        return InventoryTotals.builder()
                .load(getTotalWeight())
                .maxLoad(owner.getMaxLoad())
                .usedSlots(getNonQuestSize())
                .adena(getAdenaIncludingPending())
                .build();
    }

    private InventoryShown.Block block() {
        return hasInventoryBlock()
                ? new InventoryShown.Block(
                        blockMode == 1, Arrays.stream(blockItems).boxed().toList())
                : null;
    }

    @Override
    protected void addItem(Item item) {
        if (!holds(item)) {
            watch.comes(item);
        }

        // A re-added item replaces its own entry, so it must not count twice.
        if (item.isQuestItem() && !holds(item)) {
            questItemSize++;
        }

        super.addItem(item);
        if (item.getId() == ADENA_ID) {
            adenaInstance = item;
        }
        runeMoved(item);
    }

    @Override
    protected boolean removeItem(Item item) {
        if (holds(item)) {
            watch.leaves(item);
        }

        PlayerInventoryHooks.current().leaves(owner, item);

        if (!super.removeItem(item)) {
            return false;
        }

        if (item.equals(adenaInstance)) {
            adenaInstance = null;
        }

        if (item.isQuestItem()) {
            questItemSize--;
        }

        runeMoved(item);
        return true;
    }

    // Before the entry into the world the skills of the class are not in yet.
    private void runeMoved(Item item) {
        if (isRune(item) && watch.isWatched()) {
            settleRunes();
        }
    }

    private static boolean isRune(Item item) {
        return item.getItemType() == EtcItemType.RUNE;
    }

    private void settleRunes() {
        final List<Skill> skills = new ArrayList<>();
        for (Item item : liveItems()) {
            if (isRune(item)) {
                EquipmentBonus.skillsOf(item).stream().filter(Skill::isPassive).forEach(skills::add);
            }
        }
        PlayerInventoryHooks.current()
                .skills()
                .give(
                        owner,
                        GivenSkills.builder()
                                .giver(GivenSkills.Giver.RUNES)
                                .skills(skills)
                                .putOn(List.of())
                                .build());
    }

    /** All that the bag gives, once the skills of the class are in. */
    public void settleWithRunes() {
        WorldPartition.assertOwner();
        settle();
        settleRunes();
    }

    @Override
    protected void clearItems() {
        super.clearItems();
        watch.forgetAll();
        adenaInstance = null;
        questItemSize = 0;
    }

    public int getQuestSize() {
        WorldPartition.assertOwner();
        return sizeOf(true);
    }

    public int getNonQuestSize() {
        WorldPartition.assertOwner();
        return sizeOf(false);
    }

    public int freeSlots(boolean questInventory) {
        WorldPartition.assertOwner();
        final int limit = questInventory ? owner.getQuestInventoryLimit() : owner.getInventoryLimit();
        return Math.max(limit - sizeOf(questInventory), 0);
    }

    private int sizeOf(boolean questInventory) {
        return questInventory ? questItemSize : liveItems().size() - questItemSize;
    }

    @Override
    public void refreshWeight() {
        WorldPartition.assertOwner();
        super.refreshWeight();
        PlayerInventoryHooks.current().weightChanged(owner);
    }

    @Override
    public void restore(List<ItemEntity> stored) {
        WorldPartition.assertOwner();
        super.restore(stored);
        findAdena();
    }

    private void findAdena() {
        adenaInstance = getItemByItemIdIncludingPending(ADENA_ID);
    }

    public boolean checkInventorySlotsAndWeight(
            List<ItemTemplate> itemList, boolean sendMessage, boolean sendSkillMessage) {
        WorldPartition.assertOwner();
        int lootWeight = 0;
        int requiredSlots = 0;
        if (itemList != null) {
            for (ItemTemplate item : itemList) {
                if (!item.isStackable() || (getInventoryItemCount(item.getId(), -1) <= 0)) {
                    requiredSlots++;
                }

                lootWeight += item.getWeight();
            }
        }

        final boolean inventoryStatusOK = validateCapacity(requiredSlots) && validateWeight(lootWeight);
        if (!inventoryStatusOK && sendMessage) {
            owner.tell(MessageKey.YOUR_INVENTORY_IS_FULL);
            if (sendSkillMessage) {
                owner.tell(MessageKey.WEIGHT_AND_VOLUME_LIMIT_HAVE_BEEN_EXCEEDED_THAT_SKILL_IS_CURRENTLY_UNAVAILABLE);
            }
        }

        return inventoryStatusOK;
    }

    public boolean validateCapacityByItemId(int itemId) {
        WorldPartition.assertOwner();
        // The walk over the bag comes last: auto loot asks this of every member of a party.
        if (validateCapacity(1, ItemData.getInstance().getTemplate(itemId).isQuestItem())) {
            return true;
        }
        final Item held = getItemByItemIdIncludingPending(itemId);
        return (held != null) && held.isStackable();
    }

    @Override
    public boolean validateCapacity(long slots) {
        WorldPartition.assertOwner();
        return validateCapacity(slots, false);
    }

    @Override
    public boolean hasSlots(long slots, long questSlots) {
        WorldPartition.assertOwner();
        return validateCapacity(slots, false) && validateCapacity(questSlots, true);
    }

    public boolean validateCapacity(long slots, boolean questItem) {
        WorldPartition.assertOwner();
        // What only joins stacks always has room: a reward may have filled the bag above its limit.
        if (slots <= 0) {
            return true;
        }
        final int limit = questItem ? owner.getQuestInventoryLimit() : owner.getInventoryLimit();
        return (sizeOf(questItem) + slots) <= limit;
    }

    @Override
    public boolean validateWeight(long weight) {
        WorldPartition.assertOwner();
        if (owner.isGM()
                && GameMasterStates.isOnDiet(owner)
                && owner.getAccessLevel().allowTransaction()) {
            return true;
        }

        return ((totalWeight + weight) <= owner.getMaxLoad());
    }

    public void setInventoryBlock(int[] items, int mode) {
        WorldPartition.assertOwner();
        blockMode = mode;
        blockItems = items;

        show(false);
    }

    public void unblock() {
        WorldPartition.assertOwner();
        blockMode = -1;
        blockItems = null;

        show(false);
    }

    public boolean hasInventoryBlock() {
        WorldPartition.assertOwner();
        return (blockMode > -1) && (blockItems != null) && (blockItems.length > 0);
    }

    public void blockAllItems() {
        WorldPartition.assertOwner();
        // An empty list means no block, so allow-only mode gets one id past the item table.
        setInventoryBlock(new int[] {(ItemData.getInstance().getArraySize() + 2)}, 1);
    }

    /** Takes a worn item off, and what cannot stay without it. */
    public void takeOff(Item worn) {
        WorldPartition.assertOwner();
        unEquipItemInSlotAndRecord(worn.getLocationSlot());
        owner.broadcastUserInfo();
    }

    public boolean canManipulateWithItemId(int itemId) {
        WorldPartition.assertOwner();
        return ((blockMode != 0) || !ArrayUtils.contains(blockItems, itemId))
                && ((blockMode != 1) || ArrayUtils.contains(blockItems, itemId));
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + owner + "]";
    }

    @Override
    void give(EquipmentBonus bonus) {
        give(bonus, justPutOn, false);
    }

    private void give(EquipmentBonus bonus, List<Item> putOn, boolean anew) {
        super.give(bonus);
        SkillTriggers.set(owner, bonus.triggers());
        PlayerInventoryHooks.current()
                .skills()
                .give(
                        owner,
                        GivenSkills.builder()
                                .giver(GivenSkills.Giver.WORN)
                                .skills(bonus.skills())
                                .putOn(putOn)
                                .anew(anew)
                                .build());
    }

    @Override
    void changed(List<Item> items) {
        // Before the entry into the world they are the stored items, and nothing is new.
        final boolean entered = watch.isWatched();
        if (entered) {
            justPutOn = items.stream().filter(Item::isEquipped).toList();
        }
        try {
            for (Item item : items) {
                final Skill ofTakingOff =
                        item.isEquipped() ? null : item.getTemplate().getUnequipSkill();
                if (ofTakingOff != null) {
                    // It may end a transformation, which reckons the worn items ahead of the change below.
                    ofTakingOff.activateSkill(owner, List.of(owner));
                }
            }

            super.changed(items);
        } finally {
            justPutOn = List.of();
        }
        items.stream().filter(item -> !item.isEquipped()).forEach(PlayerInventory::wearOutWithoutEnergy);
        if (entered) {
            // The entry itself starts what is worn by then.
            items.stream()
                    .filter(item -> item.isEquipped() && item.isShadowItem())
                    .forEach(Item::scheduleConsumeManaTask);
            PlayerInventoryHooks.current().wornChanged(owner);
            // Only a complete set allows it.
            if (!isPaperdollSlotEmpty(PAPERDOLL_CLOAK)) {
                owner.checkItemRestriction();
            }
        }
        owner.broadcastUserInfo();
    }

    /** After a change of the class, which ended all cooldowns: as if all that is worn had just been put on. */
    public void wearAnew() {
        WorldPartition.assertOwner();
        give(EquipmentBonus.of(this), getPaperdollItems(), true);
    }

    @Override
    void moveWhatGoesWith(int slot, Item takenOff, Item putOn) {
        if (slot == PAPERDOLL_RHAND) {
            if ((takenOff != null) && needsAmmunition(takenOff)) {
                setPaperdollItem(PAPERDOLL_LHAND, null);
            }
            final Item ammunition = putOn == null ? null : ammunitionFor(putOn);
            if (ammunition != null) {
                setPaperdollItem(PAPERDOLL_LHAND, ammunition);
            }
        } else if ((slot == PAPERDOLL_RBRACELET) && (takenOff != null)) {
            for (int talisman = PAPERDOLL_DECO1; talisman <= PAPERDOLL_DECO6; talisman++) {
                setPaperdollItem(talisman, null);
            }
        }
    }

    private static boolean needsAmmunition(Item weapon) {
        return (weapon.getItemType() == WeaponType.BOW)
                || (weapon.getItemType() == WeaponType.CROSSBOW)
                || (weapon.getItemType() == WeaponType.FISHINGROD);
    }

    /** @return {@code null} when it needs none, or the bag has none; a lure is chosen by the player */
    private Item ammunitionFor(Item weapon) {
        if (weapon.getItemType() == WeaponType.BOW) {
            return findArrowForBow(weapon.getTemplate());
        }
        return weapon.getItemType() == WeaponType.CROSSBOW ? findBoltForCrossBow(weapon.getTemplate()) : null;
    }

    /**
     * Spends the energy of one worn talisman that grants the skill. A permanent talisman has no energy to spend.
     *
     * @return {@code false} when talismans grant the skill and none of them has enough energy left
     */
    public boolean spendTalisman(Skill skill) {
        WorldPartition.assertOwner();
        return payWithTalisman(skill, true);
    }

    /** What {@link #spendTalisman} will answer; for what is to be paid besides. */
    public boolean hasEnergyFor(Skill skill) {
        WorldPartition.assertOwner();
        return payWithTalisman(skill, false);
    }

    private boolean payWithTalisman(Skill skill, boolean spends) {
        boolean granted = false;
        for (int slot = PAPERDOLL_DECO1; slot <= PAPERDOLL_DECO6; slot++) {
            final Item talisman = getPaperdollItem(slot);
            if ((talisman == null) || !talisman.gives(skill)) {
                continue;
            }

            granted = true;
            final int energy = talisman.useSkillDisTime();
            if (!talisman.isShadowItem() || (talisman.getMana() >= energy)) {
                if (spends) {
                    talisman.decreaseMana(false, energy);
                }
                return true;
            }
        }

        return !granted;
    }

    /** Call when a cast is over: what has given its last energy for it goes now. */
    public void wearOutSpentItems() {
        WorldPartition.assertOwner();
        for (int slot = 0; slot < PAPERDOLL_TOTALSLOTS; slot++) {
            wearOutWithoutEnergy(getPaperdollItem(slot));
        }
    }

    private static void wearOutWithoutEnergy(Item item) {
        if ((item != null) && item.isShadowItem() && (item.getMana() == 0)) {
            item.decreaseMana(false, 0);
        }
    }
}
