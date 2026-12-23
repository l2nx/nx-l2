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
package app.l2nx.highfive.entity.itemcontainer;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.PlayerInventoryHooks;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * This class manages inventory.
 * @version $Revision: 1.13.2.9.2.12 $ $Date: 2005/03/29 23:15:15 $ rewritten 23.2.2006 by Advi
 */
@Slf4j
@SingleWriter
public abstract class Inventory extends ItemContainer {

    public static final int ADENA_ID = 57;
    public static final int ANCIENT_ADENA_ID = 5575;

    public static final int PAPERDOLL_UNDER = 0;
    public static final int PAPERDOLL_HEAD = 1;
    public static final int PAPERDOLL_HAIR = 2;
    public static final int PAPERDOLL_HAIR2 = 3;
    public static final int PAPERDOLL_NECK = 4;
    public static final int PAPERDOLL_RHAND = 5;
    public static final int PAPERDOLL_CHEST = 6;
    public static final int PAPERDOLL_LHAND = 7;
    public static final int PAPERDOLL_REAR = 8;
    public static final int PAPERDOLL_LEAR = 9;
    public static final int PAPERDOLL_GLOVES = 10;
    public static final int PAPERDOLL_LEGS = 11;
    public static final int PAPERDOLL_FEET = 12;
    public static final int PAPERDOLL_RFINGER = 13;
    public static final int PAPERDOLL_LFINGER = 14;
    public static final int PAPERDOLL_LBRACELET = 15;
    public static final int PAPERDOLL_RBRACELET = 16;
    public static final int PAPERDOLL_DECO1 = 17;
    public static final int PAPERDOLL_DECO2 = 18;
    public static final int PAPERDOLL_DECO3 = 19;
    public static final int PAPERDOLL_DECO4 = 20;
    public static final int PAPERDOLL_DECO5 = 21;
    public static final int PAPERDOLL_DECO6 = 22;
    public static final int PAPERDOLL_CLOAK = 23;
    public static final int PAPERDOLL_BELT = 24;
    public static final int PAPERDOLL_TOTALSLOTS = 25;

    public static final double MAX_ARMOR_WEIGHT = 12000;

    private final Item[] paperdoll;
    // What the change that runs has put on and taken off so far, null outside of one.
    private List<Item> changing;

    protected int totalWeight;

    private int wearedMask;

    protected Inventory() {
        paperdoll = new Item[PAPERDOLL_TOTALSLOTS];
    }

    protected abstract ItemLocation getEquipLocation();

    public Item dropItem(ItemProcessType process, int objectId, long count, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = getItemByObjectId(objectId);
        if (item == null) {
            return null;
        }

        if (item.getCount() > count) {
            item.changeCount(process, -count, actor, reference);
            item.saveUnheld();

            final Item newItem = ItemManager.createItem(process, item.getId(), count, actor, reference);
            refreshWeight();
            return newItem;
        }

        removeItem(item);
        item.setOwnerId(process, 0, actor, reference);
        item.setItemLocation(ItemLocation.VOID);

        item.saveUnheld();
        refreshWeight();
        return item;
    }

    @Override
    protected void addItem(Item item) {
        super.addItem(item);
        if (item.isEquipped()) {
            equipItem(item);
        }
    }

    @Override
    protected boolean removeItem(Item item) {
        for (int i = 0; i < paperdoll.length; i++) {
            if (paperdoll[i] == item) {
                unEquipItemInSlot(i);
            }
        }

        return super.removeItem(item);
    }

    public Item getPaperdollItem(int slot) {
        WorldPartition.assertOwner();
        return paperdoll[slot];
    }

    public boolean isPaperdollSlotEmpty(int slot) {
        WorldPartition.assertOwner();
        return paperdoll[slot] == null;
    }

    public Item getPaperdollItemByBodyPart(BodyPart bodyPart) {
        WorldPartition.assertOwner();
        final int index = BodyPart.getPaperdollIndex(bodyPart);
        return index == -1 ? null : paperdoll[index];
    }

    public int getPaperdollItemId(int slot) {
        WorldPartition.assertOwner();
        return paperdollItemId(slot);
    }

    private int paperdollItemId(int slot) {
        final Item item = paperdoll[slot];
        if (item != null) {
            if (TransmogConfig.ENABLE_TRANSMOG) {
                final int transmogId = item.getTransmogId();
                if (transmogId > 0) {
                    return transmogId;
                }
            }

            return item.getId();
        }

        return 0;
    }

    public Item getPaperdollItemByItemId(int itemId) {
        WorldPartition.assertOwner();
        for (Item item : paperdoll) {
            if ((item != null) && (item.getId() == itemId)) {
                return item;
            }
        }

        return null;
    }

    public int getPaperdollItemDisplayId(int slot) {
        WorldPartition.assertOwner();
        final Item item = paperdoll[slot];
        if (item != null) {
            if (TransmogConfig.ENABLE_TRANSMOG) {
                final int transmogId = item.getTransmogId();
                if (transmogId > 0) {
                    return transmogId;
                }
            }

            return item.getDisplayId();
        }

        return 0;
    }

    public int getPaperdollAugmentationId(int slot) {
        WorldPartition.assertOwner();
        final Item item = paperdoll[slot];
        return ((item != null) && (item.getAugmentation() != null))
                ? item.getAugmentation().getAugmentationId()
                : 0;
    }

    public int getPaperdollObjectId(int slot) {
        WorldPartition.assertOwner();
        final Item item = paperdoll[slot];
        return (item != null) ? item.getObjectId() : 0;
    }

    /** After any change of what the worn items give: an enchant, an attribute, the transformation, the olympiad mode. */
    public void settle() {
        WorldPartition.assertOwner();
        give(EquipmentBonus.of(this));
    }

    void give(EquipmentBonus bonus) {
        getOwner().getStats().equipmentChanged();
        StatChanges.put(getOwner(), this, bonus.modifiers());
    }

    /**
     * Items go on and off together and what they give is reckoned once, at the end of the outermost change.
     *
     * @return the items put on and taken off on the way, read-only
     */
    private List<Item> change(Runnable work) {
        if (changing != null) {
            work.run();
            return Collections.unmodifiableList(changing);
        }

        final List<Item> all = new ArrayList<>(2);
        changing = all;
        try {
            work.run();
        } finally {
            changing = null;
            if (!all.isEmpty()) {
                changed(all);
            }
        }
        return Collections.unmodifiableList(all);
    }

    /** @param items put on or taken off, in the order it happened */
    void changed(List<Item> items) {
        settle();
        items.forEach(Item::saveUnheld);
    }

    /** What goes with an item: another one it takes off, or one it cannot be used without. */
    void moveWhatGoesWith(int slot, Item takenOff, Item putOn) {}

    /**
     * The item must already be in the inventory.
     * @return the item previously in the slot
     */
    public Item setPaperdollItem(int slot, Item item) {
        WorldPartition.assertOwner();
        final Item old = paperdoll[slot];
        if (old != item) {
            change(() -> place(slot, item));
        }
        return old;
    }

    private void place(int slot, Item item) {
        final Item old = paperdoll[slot];
        if (old != null) {
            paperdoll[slot] = null;
            old.setItemLocation(getBaseLocation());
            changing.add(old);
            wearedMask = 0;
            for (Item worn : paperdoll) {
                if (worn != null) {
                    wearedMask |= worn.getTemplate().getItemMask();
                }
            }
        }
        if (item != null) {
            paperdoll[slot] = item;
            item.setItemLocation(getEquipLocation(), slot);
            changing.add(item);
            wearedMask |= item.getTemplate().getItemMask();
        }
        moveWhatGoesWith(slot, old, item);
    }

    /**
     * @return the items equipped or unequipped on the way, read-only
     */
    public List<Item> unEquipItemInBodySlotAndRecord(BodyPart bodyPart) {
        WorldPartition.assertOwner();
        return change(() -> unEquipItemInBodySlot(bodyPart));
    }

    public Item unEquipItemInSlot(int pdollSlot) {
        WorldPartition.assertOwner();
        return setPaperdollItem(pdollSlot, null);
    }

    /**
     * @return the items equipped or unequipped on the way, read-only
     */
    public List<Item> unEquipItemInSlotAndRecord(int slot) {
        WorldPartition.assertOwner();
        return change(() -> unEquipItemInSlot(slot));
    }

    public Item unEquipItemInBodySlot(BodyPart bodyPart) {
        WorldPartition.assertOwner();
        if (bodyPart == BodyPart.HAIRALL) {
            setPaperdollItem(PAPERDOLL_HAIR, null);
        }

        final int pdollSlot = BodyPart.getPaperdollIndex(bodyPart);
        if (pdollSlot >= 0) {
            return setPaperdollItem(pdollSlot, null);
        }

        return null;
    }

    public void equipItem(Item item) {
        WorldPartition.assertOwner();
        if (item.isPending()) {
            return;
        }

        if (getOwner() instanceof Player player) {
            if (!PlayerInventoryHooks.current().allowsToPutOn(player)) {
                return;
            }
            if (!player.isGM() && !player.isHero() && item.isHeroItem()) {
                return;
            }
        }

        final BodyPart bodyPart = item.getTemplate().getBodyPart();

        final Item formal = getPaperdollItem(PAPERDOLL_CHEST);
        if ((item.getId() != 21163 /* Wedding Bouquet */)
                && (formal != null)
                && (formal.getTemplate().getBodyPart() == BodyPart.ALLDRESS)) {
            switch (bodyPart) {
                case LR_HAND:
                case L_HAND:
                case R_HAND:
                case LEGS:
                case FEET:
                case GLOVES:
                case HEAD: {
                    return;
                }
            }
        }

        change(() -> equip(item, bodyPart));
    }

    private void equip(Item item, BodyPart bodyPart) {
        switch (bodyPart) {
            case LR_HAND: {
                setPaperdollItem(PAPERDOLL_LHAND, null);
                setPaperdollItem(PAPERDOLL_RHAND, item);
                break;
            }
            case L_HAND: {
                final Item rh = getPaperdollItem(PAPERDOLL_RHAND);
                if ((rh != null)
                        && (rh.getTemplate().getBodyPart() == BodyPart.LR_HAND)
                        && !(((rh.getItemType() == WeaponType.BOW) && (item.getItemType() == EtcItemType.ARROW))
                                || ((rh.getItemType() == WeaponType.CROSSBOW)
                                        && (item.getItemType() == EtcItemType.BOLT))
                                || ((rh.getItemType() == WeaponType.FISHINGROD)
                                        && (item.getItemType() == EtcItemType.LURE)))) {
                    setPaperdollItem(PAPERDOLL_RHAND, null);
                }

                setPaperdollItem(PAPERDOLL_LHAND, item);
                break;
            }
            case R_HAND: {
                // The arrows of a bow in the other hand go with it.
                setPaperdollItem(PAPERDOLL_RHAND, item);
                break;
            }
            case L_EAR:
            case R_EAR:
            case LR_EAR: {
                if (paperdoll[PAPERDOLL_LEAR] == null) {
                    setPaperdollItem(PAPERDOLL_LEAR, item);
                } else if (paperdoll[PAPERDOLL_REAR] == null) {
                    setPaperdollItem(PAPERDOLL_REAR, item);
                } else {
                    setPaperdollItem(PAPERDOLL_LEAR, item);
                }
                break;
            }
            case L_FINGER:
            case R_FINGER:
            case LR_FINGER: {
                if (paperdoll[PAPERDOLL_LFINGER] == null) {
                    setPaperdollItem(PAPERDOLL_LFINGER, item);
                } else if (paperdoll[PAPERDOLL_RFINGER] == null) {
                    setPaperdollItem(PAPERDOLL_RFINGER, item);
                } else {
                    setPaperdollItem(PAPERDOLL_LFINGER, item);
                }
                break;
            }
            case NECK: {
                setPaperdollItem(PAPERDOLL_NECK, item);
                break;
            }
            case FULL_ARMOR: {
                setPaperdollItem(PAPERDOLL_LEGS, null);
                setPaperdollItem(PAPERDOLL_CHEST, item);
                break;
            }
            case CHEST: {
                setPaperdollItem(PAPERDOLL_CHEST, item);
                break;
            }
            case LEGS: {
                final Item chest = getPaperdollItem(PAPERDOLL_CHEST);
                if ((chest != null) && (chest.getTemplate().getBodyPart() == BodyPart.FULL_ARMOR)) {
                    setPaperdollItem(PAPERDOLL_CHEST, null);
                }

                setPaperdollItem(PAPERDOLL_LEGS, item);
                break;
            }
            case FEET: {
                setPaperdollItem(PAPERDOLL_FEET, item);
                break;
            }
            case GLOVES: {
                setPaperdollItem(PAPERDOLL_GLOVES, item);
                break;
            }
            case HEAD: {
                setPaperdollItem(PAPERDOLL_HEAD, item);
                break;
            }
            case HAIR: {
                final Item hair = getPaperdollItem(PAPERDOLL_HAIR);
                if ((hair != null) && (hair.getTemplate().getBodyPart() == BodyPart.HAIRALL)) {
                    setPaperdollItem(PAPERDOLL_HAIR2, null);
                } else {
                    setPaperdollItem(PAPERDOLL_HAIR, null);
                }

                setPaperdollItem(PAPERDOLL_HAIR, item);
                break;
            }
            case HAIR2: {
                final Item hair2 = getPaperdollItem(PAPERDOLL_HAIR);
                if ((hair2 != null) && (hair2.getTemplate().getBodyPart() == BodyPart.HAIRALL)) {
                    setPaperdollItem(PAPERDOLL_HAIR, null);
                } else {
                    setPaperdollItem(PAPERDOLL_HAIR2, null);
                }

                setPaperdollItem(PAPERDOLL_HAIR2, item);
                break;
            }
            case HAIRALL: {
                setPaperdollItem(PAPERDOLL_HAIR2, null);
                setPaperdollItem(PAPERDOLL_HAIR, item);
                break;
            }
            case UNDERWEAR: {
                setPaperdollItem(PAPERDOLL_UNDER, item);
                break;
            }
            case BACK: {
                setPaperdollItem(PAPERDOLL_CLOAK, item);
                break;
            }
            case L_BRACELET: {
                setPaperdollItem(PAPERDOLL_LBRACELET, item);
                break;
            }
            case R_BRACELET: {
                setPaperdollItem(PAPERDOLL_RBRACELET, item);
                break;
            }
            case DECO: {
                equipTalisman(item);
                break;
            }
            case BELT: {
                setPaperdollItem(PAPERDOLL_BELT, item);
                break;
            }
            case ALLDRESS: {
                setPaperdollItem(PAPERDOLL_LEGS, null);
                setPaperdollItem(PAPERDOLL_LHAND, null);
                setPaperdollItem(PAPERDOLL_RHAND, null);
                setPaperdollItem(PAPERDOLL_HEAD, null);
                setPaperdollItem(PAPERDOLL_FEET, null);
                setPaperdollItem(PAPERDOLL_GLOVES, null);
                setPaperdollItem(PAPERDOLL_CHEST, item);
                break;
            }
            default: {
                log.warn("Unknown body slot {} for Item ID: {}", bodyPart, item.getId());
                break;
            }
        }
    }

    @Override
    protected void refreshWeight() {
        long weight = 0;
        for (Item item : liveItems()) {
            if (item.getTemplate() != null) {
                weight += item.getTemplate().getWeight() * item.getCount();
            }
        }

        totalWeight = (int) Math.min(weight, Integer.MAX_VALUE);
    }

    public Item findArrowForBow(ItemTemplate bow) {
        WorldPartition.assertOwner();
        return bow == null ? null : findAmmunition(bow, EtcItemType.ARROW);
    }

    public Item findBoltForCrossBow(ItemTemplate crossbow) {
        WorldPartition.assertOwner();
        return findAmmunition(crossbow, EtcItemType.BOLT);
    }

    private Item findAmmunition(ItemTemplate weapon, EtcItemType type) {
        for (Item item : freeItems(item -> item.isEtcItem()
                && (item.getTemplate().getCrystalTypePlus() == weapon.getCrystalTypePlus())
                && (item.getEtcItem().getItemType() == type))) {
            return item;
        }

        return null;
    }

    @Override
    public void restore(List<ItemEntity> stored) {
        WorldPartition.assertOwner();
        change(() -> stored.forEach(row -> restoreItem(Item.restoreStored(getOwnerId(), row))));

        refreshWeight();
    }

    /** Takes items that are in memory already, such as the pet items its master keeps. */
    protected void restoreKept(Collection<Item> items) {
        change(() -> items.forEach(this::restoreItem));

        refreshWeight();
    }

    private void restoreItem(Item item) {
        if (item == null) {
            return;
        }

        if (getOwner() instanceof Player player) {
            if (!player.isGM() && !player.isHero() && item.isHeroItem()) {
                item.setItemLocation(ItemLocation.INVENTORY);
            }
        }

        LiveItems.add(item);

        if (item.isStackable() && (getItemByItemIdIncludingPending(item.getId()) != null)) {
            addItem(ItemProcessType.RESTORE, item, getOwner().controller(), null);
        } else {
            addItem(item);
        }
        // Its skill opens the slots of the talismans, which come after it.
        if (item == paperdoll[PAPERDOLL_RBRACELET]) {
            settle();
        }
    }

    public int getTalismanSlots() {
        WorldPartition.assertOwner();
        return getOwner().controller().getStat().getTalismanSlots();
    }

    private void equipTalisman(Item item) {
        if (getTalismanSlots() == 0) {
            return;
        }

        for (int i = PAPERDOLL_DECO1; i < (PAPERDOLL_DECO1 + getTalismanSlots()); i++) {
            if ((paperdoll[i] != null) && (paperdollItemId(i) == item.getId())) {
                setPaperdollItem(i, item);
                return;
            }
        }

        for (int i = PAPERDOLL_DECO1; i < (PAPERDOLL_DECO1 + getTalismanSlots()); i++) {
            if (paperdoll[i] == null) {
                setPaperdollItem(i, item);
                return;
            }
        }

        setPaperdollItem(PAPERDOLL_DECO1, item);
    }

    public boolean canEquipCloak() {
        WorldPartition.assertOwner();
        return getOwner().controller().getStat().canEquipCloak();
    }

    @SafeVarargs
    public final List<Item> getPaperdollItems(Predicate<Item>... filters) {
        WorldPartition.assertOwner();
        final ObjectArrayList<Item> items = new ObjectArrayList<>(PAPERDOLL_TOTALSLOTS);
        for (Item item : paperdoll) {
            if (item != null) {
                items.add(item);
            }
        }

        // The filters are the caller's code, so they run after the walk.
        for (Predicate<Item> filter : filters) {
            items.removeIf(filter.negate());
        }

        return ObjectLists.unmodifiable(items);
    }

    public int getTotalWeight() {
        WorldPartition.assertOwner();
        return totalWeight;
    }

    public int getWearedMask() {
        WorldPartition.assertOwner();
        return wearedMask;
    }
}
