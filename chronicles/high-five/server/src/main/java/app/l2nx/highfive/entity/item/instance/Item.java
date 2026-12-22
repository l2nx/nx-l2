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
package app.l2nx.highfive.entity.item.instance;

import static app.l2nx.highfive.entity.itemcontainer.Inventory.ADENA_ID;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.engine.core.persistence.value.PendingItems;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.holders.DropProtection;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.item.type.ItemType;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemPickup;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemBypassEvent;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemTalk;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import app.l2nx.highfive.mechanics.options.Options;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.variables.ItemVariables;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.AwaitedStacks;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.taskmanagers.ItemLifeTimeTaskManager;
import app.l2nx.highfive.taskmanagers.ItemManaTaskManager;
import app.l2nx.highfive.util.GMAudit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Slf4j
@SingleWriter
public class Item extends WorldObject {

    private static final Logger ITEM_LOG = LoggerFactory.getLogger("item");

    // What a save writes; once built, replaced whole by #store alone, so the save knows by the instance that nothing
    // changed.
    private ItemRow row;

    /** {@code null} until the item is stored or told of for the first time. */
    private UUID persistentId;

    private Player owner;

    private boolean falling;

    private long initCount;

    private boolean countDecrease = false;

    private final int id;

    private final ItemTemplate template;

    // With the bonus it gives now; the row holds its id.
    private Augmentation augmentation = null;

    private boolean consumingMana = false;

    private long dropTime;

    private boolean published = false;

    private boolean protectedItem;

    // @formatter:off
    public static final int[] DEFAULT_ENCHANT_OPTIONS = {0, 0, 0};
    // @formatter:on

    // Of the stored row, as the last write of this server saw it; 0 while the item has none.
    private long version;
    private ItemHolding holder;
    // The character that held the item last: a save of it in flight writes the row under the version before.
    private ItemHolding releasedBy;

    // With the bonuses they give now; the row holds their values.
    private Elementals[] elementals = null;

    // Of the row, read when first asked for.
    private ItemVariables variables;

    private ScheduledFuture<?> itemLootShedule = null;

    private final DropProtection dropProtection = new DropProtection();

    private int shotsMask = 0;

    private final List<Options> enchantOptions = new ArrayList<>();

    public Item(int objectId, int itemId) {
        this(objectId, itemId, ItemData.getInstance().getTemplate(itemId));
    }

    public Item(int objectId, ItemTemplate itemTemplate) {
        this(objectId, itemTemplate.getId(), itemTemplate);
    }

    private Item(int objectId, int itemId, ItemTemplate itemTemplate) {
        super(objectId);
        setInstanceType(InstanceType.Item);
        if ((itemId == 0) || (itemTemplate == null)) {
            throw new IllegalArgumentException();
        }

        id = itemId;
        template = itemTemplate;
        super.setName(template.getName());
        final long expiresAt =
                template.getTime() == -1 ? -1 : ClockBridge.wallMillis() + (template.getTime() * 60 * 1000);
        row = ItemRow.builder()
                .itemTemplateId(id)
                .count(1)
                .location(ItemLocation.VOID)
                .mana(template.getDuration())
                .expiresAt(instantOrNull(expiresAt))
                .build();
        scheduleLifeTimeTask();
    }

    public Item(int itemId) {
        this(IdManager.getInstance().getNextId(), itemId);
    }

    /** The only way to change what is stored of the item; an equal row changes nothing. */
    private void store(ItemRow changed) {
        if (!changed.equals(row)) {
            // The client sees neither the variables of an item nor the pet of a control item, which changes with every
            // save.
            if ((holder != null)
                    && (changed.variables() == row.variables())
                    && Objects.equals(changed.pet(), row.pet())) {
                holder.beforeChange(this);
            }
            row = changed;
        }
    }

    public int getOwnerId() {
        WorldPartition.assertOwner();
        return row.ownerId();
    }

    public long getCount() {
        WorldPartition.assertOwner();
        return row.count();
    }

    public long getInitCount() {
        WorldPartition.assertOwner();
        return initCount;
    }

    public long getTime() {
        WorldPartition.assertOwner();
        return row.expiresAt() == null ? -1 : row.expiresAt().toEpochMilli();
    }

    public void setCountDecrease(boolean countDecrease) {
        WorldPartition.assertOwner();
        this.countDecrease = countDecrease;
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public ItemTemplate getTemplate() {
        WorldPartition.assertOwner();
        return template;
    }

    public ItemLocation getItemLocation() {
        WorldPartition.assertOwner();
        return row.location();
    }

    public int getLocationSlot() {
        WorldPartition.assertOwner();
        return row.locationSlot();
    }

    public int getEnchantLevel() {
        WorldPartition.assertOwner();
        return row.enchantLevel();
    }

    public Augmentation getAugmentation() {
        WorldPartition.assertOwner();
        return augmentation;
    }

    public int getMana() {
        WorldPartition.assertOwner();
        return row.mana();
    }

    public int getCustomType1() {
        WorldPartition.assertOwner();
        return row.customType1();
    }

    public void setCustomType1(int customType1) {
        WorldPartition.assertOwner();
        store(row.toBuilder().customType1(customType1).build());
    }

    public int getCustomType2() {
        WorldPartition.assertOwner();
        return row.customType2();
    }

    public void setCustomType2(int customType2) {
        WorldPartition.assertOwner();
        store(row.toBuilder().customType2(customType2).build());
    }

    public long getDropTime() {
        WorldPartition.assertOwner();
        return dropTime;
    }

    public void setDropTime(long dropTime) {
        WorldPartition.assertOwner();
        this.dropTime = dropTime;
        storePlace(isKeptOnGround());
    }

    public boolean isPublished() {
        WorldPartition.assertOwner();
        return published;
    }

    /**
     * A copy: callers cannot add or drop an attribute, but a value change on a shared {@link Elementals} writes
     * through.
     */
    public Elementals[] getElementals() {
        WorldPartition.assertOwner();
        return elementals == null ? null : elementals.clone();
    }

    public int elementalCount() {
        WorldPartition.assertOwner();
        return elementals == null ? 0 : elementals.length;
    }

    public boolean hasElementals() {
        WorldPartition.assertOwner();
        return elementals != null;
    }

    public void setItemLootShedule(ScheduledFuture<?> itemLootShedule) {
        WorldPartition.assertOwner();
        this.itemLootShedule = itemLootShedule;
    }

    public DropProtection getDropProtection() {
        WorldPartition.assertOwner();
        return dropProtection;
    }

    // Does not remove the item from the World all-objects registry.
    public void pickupMe(Creature creature) {
        WorldPartition.assertOwner();
        final WorldRegion oldregion = getWorldRegion();

        Replication.emit(creature, new GroundItemTaken(getObjectId(), creature.getObjectId(), new ObjectPlace(this)));

        setSpawned(false);

        if (MercTicketManager.getInstance().getTicketCastleId(id) > 0) {
            MercTicketManager.getInstance().removeTicket(this);
        }

        World.removeVisibleObject(this, oldregion);
        setWorldRegion(null);
        if (isKeptOnGround()) {
            leaveGround();
            // Joins the move of the pickup, which then waits for a write of the row still running.
            saveUnheld();
        }

        if (creature instanceof Player player) {
            if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_ITEM_PICKUP, getTemplate())) {
                EventDispatcher.getInstance().notifyEventAsync(new OnPlayerItemPickup(player, this), getTemplate());
            } else if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_ITEM_PICKUP, player)) {
                EventDispatcher.getInstance().notifyEventAsync(new OnPlayerItemPickup(player, this), player);
            }
        }
    }

    public void setOwnerId(ItemProcessType process, int ownerId, Player creator, Object reference) {
        WorldPartition.assertOwner();
        setOwnerId(ownerId);

        if ((GeneralConfig.LOG_ITEMS && ((!GeneralConfig.LOG_ITEMS_SMALL_LOG) && (!GeneralConfig.LOG_ITEMS_IDS_ONLY)))
                || (GeneralConfig.LOG_ITEMS_SMALL_LOG && (template.isEquipable() || (template.getId() == ADENA_ID)))
                || (GeneralConfig.LOG_ITEMS_IDS_ONLY && GeneralConfig.LOG_ITEMS_IDS_LIST.contains(template.getId()))) {
            if (row.enchantLevel() > 0) {
                ITEM_LOG.info(
                        "SETOWNER:{}, item {}:+{} {}({}), {}, {}",
                        process,
                        getObjectId(),
                        row.enchantLevel(),
                        template.getName(),
                        row.count(),
                        creator,
                        reference);
            } else {
                ITEM_LOG.info(
                        "SETOWNER:{}, item {}:{}({}), {}, {}",
                        process,
                        getObjectId(),
                        template.getName(),
                        row.count(),
                        creator,
                        reference);
            }
        }

        if ((creator != null) && creator.isGM() && GeneralConfig.GMAUDIT) {
            final String targetName =
                    (creator.getTarget() != null ? creator.getTarget().getName() : "no-target");
            String referenceName = "no-reference";
            if (reference instanceof WorldObject) {
                referenceName =
                        ((WorldObject) reference).getName() != null ? ((WorldObject) reference).getName() : "no-name";
            } else if (reference instanceof String) {
                referenceName = (String) reference;
            }

            GMAudit.logAction(
                    creator.toString(),
                    process + "(id: " + id + " name: " + getName() + ")",
                    targetName,
                    "Object referencing this action is: " + referenceName);
        }
    }

    public void setOwnerId(int ownerId) {
        WorldPartition.assertOwner();
        if (ownerId == row.ownerId()) {
            return;
        }

        removeSkillsFromOwner();

        owner = null;
        store(row.toBuilder().ownerId(ownerId).build());

        giveSkillsToOwner();
    }

    public void setItemLocation(ItemLocation loc) {
        WorldPartition.assertOwner();
        setItemLocation(loc, 0, true);
    }

    public void setItemLocation(ItemLocation loc, int locData) {
        WorldPartition.assertOwner();
        setItemLocation(loc, locData, true);
    }

    public void setItemLocation(ItemLocation loc, int locData, boolean checkSkills) {
        WorldPartition.assertOwner();
        if ((loc == row.location()) && (locData == row.locationSlot())) {
            return;
        }

        if (checkSkills) {
            removeSkillsFromOwner();
        }

        store(row.toBuilder().location(loc).locationSlot(locData).build());

        if (checkSkills) {
            giveSkillsToOwner();
        }
    }

    public void setCount(long count) {
        WorldPartition.assertOwner();
        if (row.count() == count) {
            return;
        }

        store(row.toBuilder().count(count >= -1 ? count : 0).build());
    }

    public void changeCount(ItemProcessType process, long count, Player creator, Object reference) {
        WorldPartition.assertOwner();
        if (count == 0) {
            return;
        }

        final long old = row.count();
        final long max = id == ADENA_ID ? PlayerConfig.MAX_ADENA : Long.MAX_VALUE;
        if ((count > 0) && (row.count() > (max - count))) {
            // Who gives asks for the room first.
            log.error("{} of {} were lost at the limit of {}", count - (max - old), this, max);
            setCount(max);
        } else {
            setCount(row.count() + count);
        }

        if (row.count() < 0) {
            setCount(0);
        }

        if ((process != null) && (process != ItemProcessType.NONE)) {
            if ((GeneralConfig.LOG_ITEMS
                            && ((!GeneralConfig.LOG_ITEMS_SMALL_LOG) && (!GeneralConfig.LOG_ITEMS_IDS_ONLY)))
                    || (GeneralConfig.LOG_ITEMS_SMALL_LOG && (template.isEquipable() || (template.getId() == ADENA_ID)))
                    || (GeneralConfig.LOG_ITEMS_IDS_ONLY
                            && GeneralConfig.LOG_ITEMS_IDS_LIST.contains(template.getId()))) {
                if (row.enchantLevel() > 0) {
                    ITEM_LOG.info(
                            "CHANGE:{}, item {}:+{} {}({}), PrevCount({}), {}, {}",
                            process,
                            getObjectId(),
                            row.enchantLevel(),
                            template.getName(),
                            row.count(),
                            old,
                            creator,
                            reference);
                } else {
                    ITEM_LOG.info(
                            "CHANGE:{}, item {}:{}({}), PrevCount({}), {}, {}",
                            process,
                            getObjectId(),
                            template.getName(),
                            row.count(),
                            old,
                            creator,
                            reference);
                }
            }

            if ((creator != null) && creator.isGM() && GeneralConfig.GMAUDIT) {
                final String targetName =
                        (creator.getTarget() != null ? creator.getTarget().getName() : "no-target");
                String referenceName = "no-reference";
                if (reference instanceof WorldObject) {
                    referenceName = ((WorldObject) reference).getName() != null
                            ? ((WorldObject) reference).getName()
                            : "no-name";
                } else if (reference instanceof String) {
                    referenceName = (String) reference;
                }

                GMAudit.logAction(
                        creator.toString(),
                        process + "(id: " + id + " objId: " + getObjectId() + " name: " + getName() + " count: " + count
                                + ")",
                        targetName,
                        "Object referencing this action is: " + referenceName);
            }
        }
    }

    public boolean isEnchantable() {
        WorldPartition.assertOwner();
        if ((row.location() == ItemLocation.INVENTORY) || (row.location() == ItemLocation.PAPERDOLL)) {
            return template.isEnchantable();
        }

        return false;
    }

    public boolean isEquipable() {
        WorldPartition.assertOwner();
        return (template.getBodyPart() != BodyPart.NONE)
                && (template.getItemType() != EtcItemType.ARROW)
                && (template.getItemType() != EtcItemType.BOLT)
                && (template.getItemType() != EtcItemType.LURE);
    }

    public boolean isEquipped() {
        WorldPartition.assertOwner();
        return (row.location() == ItemLocation.PAPERDOLL) || (row.location() == ItemLocation.PET_EQUIP);
    }

    public ItemType getItemType() {
        WorldPartition.assertOwner();
        return template.getItemType();
    }

    public int getDisplayId() {
        WorldPartition.assertOwner();
        return template.getDisplayId();
    }

    public boolean isEtcItem() {
        WorldPartition.assertOwner();
        return template instanceof EtcItem;
    }

    public boolean isWeapon() {
        WorldPartition.assertOwner();
        return template instanceof Weapon;
    }

    public boolean isArmor() {
        WorldPartition.assertOwner();
        return template instanceof Armor;
    }

    public EtcItem getEtcItem() {
        WorldPartition.assertOwner();
        if (template instanceof EtcItem) {
            return (EtcItem) template;
        }

        return null;
    }

    public Weapon getWeaponItem() {
        WorldPartition.assertOwner();
        if (template instanceof Weapon) {
            return (Weapon) template;
        }

        return null;
    }

    public Armor getArmorItem() {
        WorldPartition.assertOwner();
        if (template instanceof Armor) {
            return (Armor) template;
        }

        return null;
    }

    public int getCrystalCount() {
        WorldPartition.assertOwner();
        return template.getCrystalCount(row.enchantLevel());
    }

    public int getReferencePrice() {
        WorldPartition.assertOwner();
        return template.getReferencePrice();
    }

    public String getItemName() {
        WorldPartition.assertOwner();
        return template.getName();
    }

    public int getReuseDelay() {
        WorldPartition.assertOwner();
        return template.getReuseDelay();
    }

    public int getSharedReuseGroup() {
        WorldPartition.assertOwner();
        return template.getSharedReuseGroup();
    }

    public boolean isStackable() {
        WorldPartition.assertOwner();
        return template.isStackable();
    }

    public boolean isDropable() {
        WorldPartition.assertOwner();
        if (!template.isDropable()) {
            return false;
        }

        if (isEquipable() && (getTransmogId() > 0)) {
            return false;
        }

        if (isAugmented()) {
            return PlayerConfig.ALT_ALLOW_AUGMENT_TRADE;
        }

        return true;
    }

    public boolean isDestroyable() {
        WorldPartition.assertOwner();
        if (!template.isDestroyable()) {
            return false;
        }

        if (isAugmented()) {
            return PlayerConfig.ALT_ALLOW_AUGMENT_DESTROY;
        }

        return true;
    }

    public boolean isTradeable() {
        WorldPartition.assertOwner();
        if (!template.isTradeable()) {
            return false;
        }

        if (isEquipable() && (getTransmogId() > 0)) {
            return false;
        }

        if (isAugmented()) {
            return PlayerConfig.ALT_ALLOW_AUGMENT_TRADE;
        }

        return true;
    }

    public boolean isSellable() {
        WorldPartition.assertOwner();
        if (!template.isSellable()) {
            return false;
        }

        if (isEquipable() && (getTransmogId() > 0)) {
            return false;
        }

        if (isAugmented()) {
            return PlayerConfig.ALT_ALLOW_AUGMENT_TRADE;
        }

        return true;
    }

    public boolean isDepositable(boolean isPrivateWareHouse) {
        WorldPartition.assertOwner();
        if (!template.isDepositable() || isEquipped()) {
            return false;
        }

        if (!isPrivateWareHouse && (!isTradeable() || isShadowItem())) {
            return false;
        }

        return true;
    }

    public boolean isPotion() {
        WorldPartition.assertOwner();
        return template.isPotion();
    }

    public boolean isElixir() {
        WorldPartition.assertOwner();
        return template.isElixir();
    }

    public boolean isScroll() {
        WorldPartition.assertOwner();
        return template.isScroll();
    }

    public boolean isHeroItem() {
        WorldPartition.assertOwner();
        return template.isHeroItem();
    }

    public boolean isCommonItem() {
        WorldPartition.assertOwner();
        return template.isCommon();
    }

    public boolean isPvp() {
        WorldPartition.assertOwner();
        return template.isPvpItem();
    }

    public boolean isOlyRestrictedItem() {
        WorldPartition.assertOwner();
        return template.isOlyRestrictedItem();
    }

    public boolean isAvailable(Player player, boolean allowAdena, boolean allowNonTradeable) {
        WorldPartition.assertOwner();
        return ((!isEquipped())
                && (template.getType2() != ItemTemplate.TYPE2_QUEST)
                && ((template.getType2() != ItemTemplate.TYPE2_MONEY)
                        || (template.getType1() != ItemTemplate.TYPE1_SHIELD_ARMOR))
                && (!player.hasSummon() || (getObjectId() != player.getSummon().getControlObjectId()))
                && !EnchantWindows.holds(player, getObjectId())
                && (allowAdena || (id != ADENA_ID))
                && (!player.isCastingNow()
                        || (player.getCurrentSkill() == null)
                        || (player.getCurrentSkill().getSkill().getItemConsumeId() != id))
                && (!player.isCastingSimultaneouslyNow()
                        || (player.getLastSimultaneousSkillCast() == null)
                        || (player.getLastSimultaneousSkillCast().getItemConsumeId() != id))
                && (allowNonTradeable
                        || (isTradeable()
                                && (!((template.getItemType() == EtcItemType.PET_COLLAR)
                                        && player.havePetInvItems())))));
    }

    public boolean isEnchanted() {
        WorldPartition.assertOwner();
        return row.enchantLevel() > 0;
    }

    public void setEnchantLevel(int level) {
        WorldPartition.assertOwner();
        final int newLevel = Math.max(0, level);
        if (row.enchantLevel() == newLevel) {
            return;
        }

        clearEnchantStats();
        store(row.toBuilder().enchantLevel(newLevel).build());
        applyEnchantStats();
        final Player wearer = isEquipped() ? getOwner() : null;
        if (wearer != null) {
            wearer.getInventory().refreshStats();
        }
    }

    public boolean isAugmented() {
        WorldPartition.assertOwner();
        return augmentation != null;
    }

    public boolean setAugmentation(Augmentation augmentation) {
        WorldPartition.assertOwner();
        if (this.augmentation != null) {
            log.info("Warning: Augment set for ({}) {} owner: {}", getObjectId(), getName(), row.ownerId());
            return false;
        }

        storeAugmentation(augmentation);

        return true;
    }

    public void removeAugmentation() {
        WorldPartition.assertOwner();
        storeAugmentation(null);
    }

    private void storeAugmentation(Augmentation augmentation) {
        this.augmentation = augmentation;
        store(row.toBuilder()
                .augmentationId(augmentation == null ? null : augmentation.getAugmentationId())
                .build());
    }

    public Elementals getElemental(byte attribute) {
        WorldPartition.assertOwner();
        if (elementals == null) {
            return null;
        }

        for (Elementals elm : elementals) {
            if (elm.getElement() == attribute) {
                return elm;
            }
        }

        return null;
    }

    public byte getAttackElementType() {
        WorldPartition.assertOwner();
        if (!isWeapon()) {
            return -2;
        } else if (template.getElementals() != null) {
            return template.getElementals()[0].getElement();
        } else if (elementals != null) {
            return elementals[0].getElement();
        }

        return -2;
    }

    public int getAttackElementPower() {
        WorldPartition.assertOwner();
        if (!isWeapon()) {
            return 0;
        } else if (template.getElementals() != null) {
            return template.getElementals()[0].getValue();
        } else if (elementals != null) {
            return elementals[0].getValue();
        }

        return 0;
    }

    public int getElementDefAttr(byte element) {
        WorldPartition.assertOwner();
        if (!isArmor()) {
            return 0;
        } else if (template.getElementals() != null) {
            final Elementals elm = template.getElemental(element);
            if (elm != null) {
                return elm.getValue();
            }
        } else if (elementals != null) {
            final Elementals elm = getElemental(element);
            if (elm != null) {
                return elm.getValue();
            }
        }

        return 0;
    }

    private void applyAttribute(byte element, int value) {
        if (elementals == null) {
            elementals = new Elementals[1];
            elementals[0] = new Elementals(element, value);
        } else {
            Elementals elm = getElemental(element);
            if (elm != null) {
                elm.setValue(value);
            } else {
                elm = new Elementals(element, value);
                final Elementals[] array = new Elementals[elementals.length + 1];
                System.arraycopy(elementals, 0, array, 0, elementals.length);
                array[elementals.length] = elm;
                elementals = array;
            }
        }
    }

    public void setElementAttr(byte element, int value) {
        WorldPartition.assertOwner();
        applyAttribute(element, value);
        storeElementals();
    }

    // Restore applies every row as is, so NONE (-1) and negative values must not be stored.
    private void storeElementals() {
        final Set<ItemElemental> stored = new HashSet<>();
        if (elementals != null) {
            for (Elementals elemental : elementals) {
                if ((elemental.getElement() >= 0) && (elemental.getValue() >= 0)) {
                    stored.add(ItemElemental.builder()
                            .element(elemental.getElement())
                            .value(elemental.getValue())
                            .build());
                }
            }
        }
        store(row.toBuilder().elementals(stored).build());
    }

    public void clearElementAttr(byte element) {
        WorldPartition.assertOwner();
        if ((getElemental(element) == null) && (element != -1)) {
            return;
        }

        Elementals[] array = null;
        if ((element != -1) && (elementals != null) && (elementals.length > 1)) {
            array = new Elementals[elementals.length - 1];
            int i = 0;
            for (Elementals elm : elementals) {
                if (elm.getElement() != element) {
                    array[i++] = elm;
                }
            }
        }

        elementals = array;
        storeElementals();
    }

    public boolean isShadowItem() {
        WorldPartition.assertOwner();
        return row.mana() >= 0;
    }

    public void decreaseMana(boolean resetConsumingMana) {
        WorldPartition.assertOwner();
        decreaseMana(resetConsumingMana, 1);
    }

    public void decreaseMana(boolean resetConsumingMana, int count) {
        WorldPartition.assertOwner();
        if (!isShadowItem()) {
            return;
        }

        store(row.toBuilder().mana(Math.max(0, row.mana() - count)).build());

        if (resetConsumingMana) {
            consumingMana = false;
        }

        final Player player = getOwner();
        if (player == null) {
            return;
        }

        MessageShownBuilder sm;
        switch (row.mana()) {
            case 10: {
                sm = MessageShown.builder(MessageKey.S1_S_REMAINING_MANA_IS_NOW_10);
                sm.item(template.getId());
                player.tell(sm.build());
                break;
            }
            case 5: {
                sm = MessageShown.builder(MessageKey.S1_S_REMAINING_MANA_IS_NOW_5);
                sm.item(template.getId());
                player.tell(sm.build());
                break;
            }
            case 1: {
                sm = MessageShown.builder(MessageKey.S1_S_REMAINING_MANA_IS_NOW_1_IT_WILL_DISAPPEAR_SOON);
                sm.item(template.getId());
                player.tell(sm.build());
                break;
            }
        }

        if (row.mana() == 0) {
            sm = MessageShown.builder(MessageKey.S1_S_REMAINING_MANA_IS_NOW_0_AND_THE_ITEM_HAS_DISAPPEARED);
            sm.item(template.getId());
            player.tell(sm.build());

            wearOut(player);
        } else if (!consumingMana && isEquipped()) {
            scheduleConsumeManaTask();
        }
    }

    public void scheduleConsumeManaTask() {
        WorldPartition.assertOwner();
        if (consumingMana) {
            return;
        }

        consumingMana = true;
        ItemManaTaskManager.getInstance().add(this);
    }

    /**
     * Hands the row of an item no loaded character holds (clan warehouse, pet, unloaded character) to the write-behind:
     * inside a move or while a linked save is uncommitted that save writes it, else a linked save of the row alone. A
     * held item's row is its holder's.
     */
    public void saveUnheld() {
        WorldPartition.assertOwner();
        if ((holder != null) || isPending()) {
            return;
        }

        // The last holder joins the save, as its commit hands the row the version the write needs.
        final List<UUID> previous = (releasedBy == null) || (releasedBy.characterId() == null)
                ? List.of()
                : List.of(releasedBy.characterId());
        final Optional<UnheldRow> unheld = ItemManager.getInstance().unheldRow(this);
        if (unheld.isEmpty()
                || (keepsNoRow() && !hasRow() && !WorldPartition.writeBehind().awaitsWrite(unheld.get()))) {
            return;
        }
        if (WorldPartition.writeBehind().linkUnheld(previous, unheld.get())) {
            releasedBy = null;
            return;
        }

        if (!previous.isEmpty() && WorldPartition.inFlightAggregates().isInFlight(previous.getFirst())) {
            // Its commit hands this item the version the write needs.
            WorldPartition.inFlightAggregates().whenIdle(previous.getFirst(), this::saveUnheld);
            return;
        }
        releasedBy = null;
        WorldPartition.writeBehind().link(List.of(), List.of(unheld.get()));
    }

    /** An item no one owns, lost or used up has its row deleted, unless it lies where a restart brings it back. */
    public boolean keepsNoRow() {
        WorldPartition.assertOwner();
        if (isKeptOnGround()) {
            return row.count() == 0;
        }
        return (row.ownerId() == 0)
                || (row.location() == ItemLocation.VOID)
                || (row.location() == ItemLocation.REFUND)
                || ((row.count() == 0) && (row.location() != ItemLocation.LEASE));
    }

    /**
     * Whether a value transaction in flight reserved the item or awaits a new stackable row; see
     * {@link ItemContainer}.
     */
    public boolean isPending() {
        WorldPartition.assertOwner();
        return isPending(WorldPartition.pendingItems(), WorldPartition.awaitedStacks());
    }

    public boolean isPending(PendingItems pending, AwaitedStacks awaited) {
        WorldPartition.assertOwner();
        // The owner of loot on the ground is who may pick it up, and no stack of his.
        return pending.isPending(getObjectId())
                || ((version == 0) && !isKeptOnGround() && awaited.isAwaited(row.ownerId(), id));
    }

    public long getVersion() {
        WorldPartition.assertOwner();
        return version;
    }

    /** Takes the version a write of the row committed. */
    public void setVersion(long version) {
        WorldPartition.assertOwner();
        this.version = version;
    }

    public ItemHolding getHolder() {
        WorldPartition.assertOwner();
        return holder;
    }

    public void setHolder(ItemHolding holder) {
        WorldPartition.assertOwner();
        if ((this.holder != null) && (holder != this.holder)) {
            releasedBy = this.holder;
        }
        final boolean taken = (this.holder == null) && (holder != null);
        this.holder = holder;
        if (taken && hasPersistentId()) {
            saveWithRow(holder);
        }
    }

    /**
     * While a write of the row is linked or running, whoever takes the item is saved with it. A character still loading
     * is saved too: the group starts after the loop task that loads and registers it.
     */
    private void saveWithRow(ItemHolding taker) {
        if (taker.characterId() == null) {
            return;
        }
        ItemManager.getInstance()
                .unheldRow(this)
                .filter(WorldPartition.writeBehind()::awaitsWrite)
                .ifPresent(row -> WorldPartition.writeBehind().link(List.of(taker.characterId()), List.of(row)));
    }

    /** {@code null} while the item controls no pet that was ever kept. */
    public PetEntity getPet() {
        WorldPartition.assertOwner();
        return row.pet();
    }

    public void setPet(PetEntity pet) {
        WorldPartition.assertOwner();
        store(row.toBuilder().pet(pet).build());
    }

    /** The key of its row. Its own for good: another object of the same row may release the handle they share. */
    public UUID getPersistentId() {
        WorldPartition.assertOwner();
        if (persistentId == null) {
            persistentId = IdManager.getInstance().assignId(getObjectId());
        }
        return persistentId;
    }

    /** Without one the item was never written. */
    public boolean hasPersistentId() {
        WorldPartition.assertOwner();
        return persistentId != null;
    }

    public boolean hasRow() {
        WorldPartition.assertOwner();
        return version > 0;
    }

    /** @return {@code null} when the template is unknown */
    public static Item restoreStored(int ownerId, ItemEntity stored) {
        WorldPartition.assertOwner();
        final Item item = restore(
                IdManager.getInstance().handleOfNewObject(stored.id()), ItemRow.of(ownerId, stored), stored.version());
        if (item != null) {
            item.persistentId = stored.id();
        }
        return item;
    }

    /** @return {@code null} when the template is unknown */
    public static Item restore(int objectId, ItemRow row, long version) {
        WorldPartition.assertOwner();
        final ItemTemplate template = ItemData.getInstance().getTemplate(row.itemTemplateId());
        if (template == null) {
            log.error("Item item_id={} not known, object_id={}", row.itemTemplateId(), objectId);
            return null;
        }

        final Item item = new Item(objectId, template);
        item.row = row;
        item.version = version;
        if (row.augmentationId() != null) {
            item.augmentation = new Augmentation(row.augmentationId());
        }
        row.elementals().forEach(elemental -> item.applyAttribute(elemental.element(), elemental.value()));
        return item;
    }

    /**
     * Does not add the item to the World all-objects registry. With SaveDroppedItem a restart brings back what a
     * creature dropped, but a cursed weapon: that one is free to appear with a monster again. What nobody dropped (a
     * mercenary ticket, a combat flag) its own mechanic puts back, so a place would bring it back twice. No instance
     * survives a restart: what a monster dropped in one goes with it, what a player dropped comes back in the common
     * world. A herb is gone within a minute anyway.
     *
     * @param dropper {@code null} for an item put on the ground by its own mechanic
     */
    public void dropMe(Creature dropper, int locX, int locY, int locZ) {
        WorldPartition.assertOwner();
        int x = locX;
        int y = locY;
        int z = locZ;

        if (dropper != null) {
            final Location dropDest = Geo.reachable(dropper, x, y, z);
            x = dropDest.getX();
            y = dropDest.getY();
            z = dropDest.getZ();
        }

        if (dropper != null) {
            setInstanceId(dropper.getInstanceId());
        } else {
            setInstanceId(0);
        }

        setSpawned(true);
        setXYZ(x, y, z);

        setDropTime(ClockBridge.wallMillis());

        final WorldRegion region = getWorldRegion();
        region.addVisibleObject(this);
        showFalling(dropper, region);

        // A character's drop, or its pet's, stays the character's row while it lies here and the character is loaded;
        // any other has none.
        holder = null;
        final Player keeper = dropper == null
                ? null
                : (dropper instanceof Player player)
                        ? player
                        : dropper.isSummon() ? dropper.asSummon().getOwner() : null;
        final boolean kept = GeneralConfig.SAVE_DROPPED_ITEM
                && (dropper != null)
                && ((keeper != null) || (getInstanceId() == 0))
                && !template.hasExImmediateEffect()
                && !CursedWeaponsManager.getInstance().isCursed(id);
        storePlace(kept);
        if (keeper != null) {
            holder = keeper.getItemHolding();
            holder.dropped(this);
        } else if (kept) {
            ItemsOnGroundManager.getInstance().dropped(this);
        }
        if (dropper instanceof Player) {
            owner = null;
        }
    }

    /** Puts an item read at start back where it lay. */
    public void restoreOnGround(GroundPlace place, long dropTime) {
        WorldPartition.assertOwner();
        setXYZ(place.x(), place.y(), place.z());
        setWorldRegion(World.regionAt(this));
        getWorldRegion().addVisibleObject(this);
        this.dropTime = dropTime;
        protectedItem = place.protectedItem();
        storePlace(true);
        setSpawned(true);
        World.addVisibleObject(this, getWorldRegion());
    }

    private void leaveGround() {
        storePlace(false);
        ItemsOnGroundManager.getInstance().left(this);
    }

    /** Whether it lies where a restart brings it back. */
    public boolean isKeptOnGround() {
        WorldPartition.assertOwner();
        return row.ground() != null;
    }

    private void storePlace(boolean kept) {
        store(row.toBuilder()
                .ground(
                        kept
                                ? GroundPlace.builder()
                                        .x(getX())
                                        .y(getY())
                                        .z(getZ())
                                        .droppedAt(protectedItem ? null : instantOrNull(dropTime))
                                        .protectedItem(protectedItem)
                                        .build()
                                : null)
                .build());
    }

    /** What is stored of the item: the same instance as long as nothing of it changes. */
    public ItemRow row() {
        WorldPartition.assertOwner();
        return row;
    }

    /**
     * The stored form of the item: its row and its children, under the version it was read or last written with.
     */
    public ItemEntity toEntity(UUID itemId, UUID ownerId) {
        WorldPartition.assertOwner();
        return ItemEntity.of(ItemColumns.of(itemId, ownerId, row), version).toBuilder()
                .augmentation(augmentationRow())
                .elementals(row.elementals())
                .variables(row.variables())
                .pet(row.pet())
                .ground(row.ground())
                .build();
    }

    /** Returns {@code saved} itself when the item still equals it: most items do not change between two saves. */
    public ItemEntity toEntity(UUID itemId, UUID ownerId, ItemEntity saved) {
        WorldPartition.assertOwner();
        return (saved != null) && isStoredAs(saved, itemId, ownerId) ? saved : toEntity(itemId, ownerId);
    }

    private boolean isStoredAs(ItemEntity saved, UUID itemId, UUID ownerId) {
        return (saved.version() == version)
                && (saved.count() == row.count())
                && (saved.location() == row.location())
                && (saved.enchantLevel() == row.enchantLevel())
                && (saved.itemTemplateId() == id)
                && (saved.customType1() == row.customType1())
                && (saved.customType2() == row.customType2())
                && saved.id().equals(itemId)
                && Objects.equals(saved.ownerId(), ownerId)
                && (saved.mailId() == null)
                && Objects.equals(saved.locationSlot(), ItemColumns.storedSlot(row.location(), row.locationSlot()))
                && Objects.equals(saved.manaLeft(), ItemColumns.storedMana(row.mana()))
                && Objects.equals(saved.expiresAt(), row.expiresAt())
                && Objects.equals(saved.augmentation(), augmentationRow())
                && saved.elementals().equals(row.elementals())
                && saved.variables().equals(row.variables())
                && Objects.equals(saved.pet(), row.pet())
                && Objects.equals(saved.ground(), row.ground());
    }

    private ItemAugmentation augmentationRow() {
        return row.augmentationId() == null ? null : new ItemAugmentation(row.augmentationId());
    }

    public void resetOwnerTimer() {
        WorldPartition.assertOwner();
        if (itemLootShedule != null) {
            itemLootShedule.cancel(true);
            itemLootShedule = null;
        }
    }

    public void setProtected(boolean isProtected) {
        WorldPartition.assertOwner();
        protectedItem = isProtected;
        storePlace(isKeptOnGround());
    }

    public boolean isProtected() {
        WorldPartition.assertOwner();
        return protectedItem;
    }

    public boolean getCountDecrease() {
        WorldPartition.assertOwner();
        return countDecrease;
    }

    public void setInitCount(int initCount) {
        WorldPartition.assertOwner();
        this.initCount = initCount;
    }

    public void restoreInitCount() {
        WorldPartition.assertOwner();
        if (countDecrease) {
            setCount(initCount);
        }
    }

    public boolean isTimeLimitedItem() {
        WorldPartition.assertOwner();
        return row.expiresAt() != null;
    }

    public long getRemainingTime() {
        WorldPartition.assertOwner();
        return getTime() - ClockBridge.wallMillis();
    }

    public void endOfLife() {
        WorldPartition.assertOwner();
        final Player player = getOwner();
        if (player == null) {
            return;
        }

        wearOut(player);

        player.tell(MessageKey.THE_LIMITED_TIME_ITEM_HAS_DISAPPEARED_BECAUSE_THE_REMAINING_TIME_RAN_OUT);
    }

    private void wearOut(Player player) {
        if (isEquipped()) {
            for (Item item : player.getInventory().unEquipItemInSlotAndRecord(getLocationSlot())) {
                item.unChargeAllShots();
            }

            player.broadcastUserInfo();
        }

        final ItemContainer holder =
                row.location() == ItemLocation.WAREHOUSE ? player.getWarehouse() : player.getInventory();
        ItemTransfers.take(ItemProcessType.DESTROY, holder, this, getCount(), player, null);
    }

    public void scheduleLifeTimeTask() {
        WorldPartition.assertOwner();
        if (!isTimeLimitedItem()) {
            return;
        }

        if (getRemainingTime() <= 0) {
            endOfLife();
        } else {
            ItemLifeTimeTaskManager.getInstance().add(this, getTime());
        }
    }

    // No copy needed: a bonus change touches the player's stats, never the item's attributes.
    public void updateElementAttrBonus(Player player) {
        WorldPartition.assertOwner();
        if (elementals == null) {
            return;
        }

        for (Elementals elm : elementals) {
            elm.updateBonus(player, isArmor());
        }
    }

    public void removeElementAttrBonus(Player player) {
        WorldPartition.assertOwner();
        if (elementals == null) {
            return;
        }

        for (Elementals elm : elementals) {
            elm.removeBonus(player);
        }
    }

    /** An epic boss leaves dozens of items before thousands of viewers: each item is one frame for all of them. */
    private void showFalling(Creature dropper, WorldRegion region) {
        falling = true;
        try {
            World.addVisibleObject(this, region);
        } finally {
            falling = false;
        }
        final GroundItemShown shown = GroundItemShown.of(this);
        Audience.emit(
                dropper == null ? shown : new GroundItemFell(dropper.getObjectId(), shown), this::forEachViewerPort);
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (!falling) {
            player.tell(GroundItemShown.of(this));
        }
    }

    public void publish() {
        WorldPartition.assertOwner();
        published = true;
    }

    // A ground item that vanishes is destroyed: its holder's save deletes the row, or, with no holder, a linked save of
    // the row alone.
    @Override
    public boolean decayMe() {
        WorldPartition.assertOwner();
        if (holder != null) {
            holder.destroyed(this);
        }
        final boolean kept = isKeptOnGround();
        if (kept) {
            leaveGround();
        }
        if (kept || ((version > 0) && (row.location() == ItemLocation.VOID))) {
            saveUnheld();
        }

        return super.decayMe();
    }

    public boolean isQuestItem() {
        WorldPartition.assertOwner();
        return template.isQuestItem();
    }

    public boolean isElementable() {
        WorldPartition.assertOwner();
        return ((row.location() == ItemLocation.INVENTORY) || (row.location() == ItemLocation.PAPERDOLL))
                && template.isElementable();
    }

    public boolean isFreightable() {
        WorldPartition.assertOwner();
        return template.isFreightable();
    }

    public int useSkillDisTime() {
        WorldPartition.assertOwner();
        return template.useSkillDisTime();
    }

    public int getOlyEnchantLevel() {
        WorldPartition.assertOwner();
        final Player player = getOwner();
        int enchant = row.enchantLevel();

        if (player == null) {
            return enchant;
        }

        if (player.isInOlympiadMode()
                && (OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT >= 0)
                && (enchant > OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT)) {
            enchant = OlympiadConfig.OLYMPIAD_ENCHANT_LIMIT;
        }

        return enchant;
    }

    public int getDefaultEnchantLevel() {
        WorldPartition.assertOwner();
        return template.getDefaultEnchantLevel();
    }

    public boolean hasPassiveSkills() {
        WorldPartition.assertOwner();
        return (template.getItemType() == EtcItemType.RUNE)
                && (row.location() == ItemLocation.INVENTORY)
                && (row.ownerId() > 0)
                && template.hasSkills();
    }

    public void giveSkillsToOwner() {
        WorldPartition.assertOwner();
        if (!template.hasSkills()) {
            return;
        }

        if (!isEquipped() && !hasPassiveSkills()) {
            return;
        }

        final Player player = getOwner();
        if (player == null) {
            return;
        }

        for (SkillHolder holder : template.getSkills()) {
            final Skill skill = holder.getSkill();
            if (skill.isPassive()) {
                player.addSkill(skill, false);
            }
        }
    }

    public void removeSkillsFromOwner() {
        WorldPartition.assertOwner();
        if (!hasPassiveSkills()) {
            return;
        }

        final Player player = getOwner();
        if (player != null) {
            for (SkillHolder holder : template.getSkills()) {
                final Skill skill = holder.getSkill();
                if (skill.isPassive()) {
                    player.removeSkill(skill, false, true);
                }
            }
        }
    }

    @Override
    public boolean isItem() {
        WorldPartition.assertOwner();
        return true;
    }

    /** @return {@code null} while nobody in the world owns it */
    public Player getOwner() {
        WorldPartition.assertOwner();
        if ((owner == null) && (row.ownerId() != 0)) {
            owner = World.getPlayer(row.ownerId());
        }

        return owner;
    }

    /** The owner has come back as another {@code Player}: {@link #getOwner} looks for that one. */
    public void forgetOwnerObject() {
        WorldPartition.assertOwner();
        owner = null;
    }

    public int getEquipReuseDelay() {
        WorldPartition.assertOwner();
        return template.getEquipReuseDelay();
    }

    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (!command.startsWith("Script")) {
            return;
        }

        final String questName = command.substring(6);
        String event = null;
        final int idx = questName.indexOf(' ');
        if (idx > 0) {
            event = questName.substring(idx).trim();
        }

        if (event != null) {
            if (EventDispatcher.getInstance().hasListener(EventType.ON_ITEM_BYPASS_EVENT, getTemplate())) {
                EventDispatcher.getInstance()
                        .notifyEventAsync(
                                OnItemBypassEvent.builder()
                                        .item(this)
                                        .player(player)
                                        .event(event)
                                        .build(),
                                getTemplate());
            }
        } else if (EventDispatcher.getInstance().hasListener(EventType.ON_ITEM_TALK, getTemplate())) {
            EventDispatcher.getInstance().notifyEventAsync(new OnItemTalk(this, player), getTemplate());
        }
    }

    @Override
    public boolean isChargedShot(ShotType type) {
        WorldPartition.assertOwner();
        return (shotsMask & type.getMask()) == type.getMask();
    }

    @Override
    public void setChargedShot(ShotType type, boolean charged) {
        WorldPartition.assertOwner();
        if (charged) {
            shotsMask |= type.getMask();
        } else {
            shotsMask &= ~type.getMask();
        }
    }

    public void unChargeAllShots() {
        WorldPartition.assertOwner();
        shotsMask = 0;
    }

    public int[] getEnchantOptions() {
        WorldPartition.assertOwner();
        final EnchantOptions op = EnchantItemOptionsData.getInstance().getOptions(this);
        if (op != null) {
            return op.getOptions();
        }

        return DEFAULT_ENCHANT_OPTIONS;
    }

    public void clearEnchantStats() {
        WorldPartition.assertOwner();
        if (enchantOptions.isEmpty()) {
            return;
        }

        final Player player = getOwner();
        if (player == null) {
            enchantOptions.clear();
            return;
        }

        try (ScratchBuffers.Snapshot<Options> applied = ScratchBuffers.snapshot(enchantOptions)) {
            for (Options op : applied) {
                op.remove(player);
            }
        }

        StatChanges.remove(player, enchantOptions);
        enchantOptions.clear();
    }

    public void applyEnchantStats() {
        WorldPartition.assertOwner();
        final Player player = getOwner();
        if (!isEquipped() || (player == null) || (getEnchantOptions() == DEFAULT_ENCHANT_OPTIONS)) {
            return;
        }

        // A class switch applies them again without clearing.
        enchantOptions.clear();
        for (int id : getEnchantOptions()) {
            final Options options = OptionData.getInstance().getOptions(id);
            if (options != null) {
                options.apply(player);
                enchantOptions.add(options);
            } else if (id != 0) {
                log.info("Item applyEnchantStats could not find option {} {} {}", id, this, player);
            }
        }

        StatChanges.put(player, enchantOptions, Options.modifiers(enchantOptions, player));
    }

    @Override
    public void setHeading(int heading) {
        WorldPartition.assertOwner();
    }

    public void stopAllTasks() {
        WorldPartition.assertOwner();
        ItemLifeTimeTaskManager.getInstance().remove(this);
    }

    public ItemVariables getVariables() {
        WorldPartition.assertOwner();
        if (variables == null) {
            variables = new ItemVariables(row.variables(), this::storeVariables);
        }
        return variables;
    }

    private void storeVariables() {
        store(row.toBuilder().variables(variables.rows()).build());
    }

    public int getTransmogId() {
        WorldPartition.assertOwner();
        if (!TransmogConfig.ENABLE_TRANSMOG) {
            return 0;
        }

        return getVariables().getInt(ItemVariables.TRANSMOG_ID, 0);
    }

    public void setTransmogId(int transmogId) {
        WorldPartition.assertOwner();
        getVariables().set(ItemVariables.TRANSMOG_ID, transmogId);
    }

    public void removeTransmog() {
        WorldPartition.assertOwner();
        getVariables().remove(ItemVariables.TRANSMOG_ID);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(template);
        sb.append('[');
        sb.append(uncheckedObjectId());
        sb.append(']');
        return sb.toString();
    }
}
