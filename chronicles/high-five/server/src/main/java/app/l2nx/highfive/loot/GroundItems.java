/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyLoot;
import app.l2nx.highfive.party.PartyLoot.Share;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** The way of an item onto the ground and off it. */
@Slf4j
public final class GroundItems {
    private static final int SCATTER = 25;
    private static final int ABOVE_THE_GROUND = 20;

    private GroundItems() {}

    /** @return what lies there now, {@code null} when the item is not in the bag of the owner */
    public static Item put(ItemProcessType process, Player owner, Item item, long count, int x, int y, int z) {
        final Item put = ItemTransfers.takeOut(process, owner, item, count, null);
        if (put != null) {
            lay(put, owner, x, y, z);
        }
        return put;
    }

    /** What a player loses falls down beside them, for anybody to take. */
    public static void putAtTheFeet(ItemProcessType process, Player owner, Item item, Creature cause) {
        final Item put = ItemTransfers.takeOut(process, owner, item, item == null ? 0 : item.getCount(), cause);
        if (put != null) {
            layAtTheFeet(put, owner);
            tellDropped(owner, put.getId());
        }
    }

    /** For what the bag has no room for: it never was in it. The others may not take it at once. */
    static void createAtTheFeet(Player owner, ItemTemplate template, long count, WorldObject from) {
        final long each = template.isStackable() ? count : 1;
        for (long put = 0; put < count; put += each) {
            final Item item = ItemManager.createItem(ItemProcessType.DROP, template.getId(), each, owner, from);
            item.setEnchantLevel(template.getDefaultEnchantLevel());
            layAtTheFeet(item, owner);
            item.getDropProtection().protect(owner);
        }
        tellDropped(owner, template.getId());
    }

    private static void tellDropped(Player owner, int itemTemplateId) {
        owner.getPort()
                .emit(MessageShown.of(MessageKey.YOU_HAVE_DROPPED_S1, new MessageParam.ItemTemplate(itemTemplateId)));
    }

    private static void layAtTheFeet(Item item, Player owner) {
        lay(item, owner, owner.getX() + scatter(), owner.getY() + scatter(), owner.getZ() + ABOVE_THE_GROUND);
    }

    private static void lay(Item item, Player owner, int x, int y, int z) {
        item.dropMe(owner, x, y, z);
        final boolean mayBeDestroyed = GeneralConfig.DESTROY_DROPPED_PLAYER_ITEM
                && (!item.isEquipable() || GeneralConfig.DESTROY_EQUIPABLE_PLAYER_ITEM);
        if (mayBeDestroyed
                && (GeneralConfig.AUTODESTROY_ITEM_AFTER > 0)
                && !GeneralConfig.LIST_PROTECTED_ITEMS.contains(item.getId())) {
            ItemsAutoDestroyTaskManager.getInstance().addItem(item);
        }
        item.setProtected(!mayBeDestroyed);
    }

    /**
     * What is refused stays where it lies. The pick up is one save: what is gained commits with whoever put the item
     * down, who holds its row while it lies there. A fresh drop has neither row nor holder.
     */
    public static void take(Playable picker, Item item) {
        WorldPartition.assertOwner();
        // Timers of a stopping server still play for those who left theirs to auto-play.
        if (WorldPartition.writeBehind().isLastSaves()) {
            return;
        }

        final PickUpRule rule = PickUpRules.of(item.getId());
        // A rule may keep something of the player in a row of its own, as a cursed weapon its karma.
        if ((rule != null) || ItemHolding.hasHolderOrRow(item)) {
            WorldPartition.writeBehind().move(() -> {
                ItemHolding.link(item.getHolder(), null);
                take(picker, item, rule);
            });
        } else {
            take(picker, item, null);
        }
    }

    private static void take(Playable picker, Item item, PickUpRule rule) {
        final Player player = picker.controller();
        final boolean byPet = picker != player;
        if (picker.isAlikeDead() || (!byPet && player.isInvisible() && !player.isGM())) {
            return;
        }

        picker.getAI().setIntentionIdle();
        if (byPet) {
            Replication.emit(picker, MovementStopped.of(picker));
        } else {
            player.getPort().emit(MovementStopped.of(player));
        }

        if (!item.isSpawned()) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }
        final ViewEvent refusal = refusal(player, byPet, item, rule);
        if (refusal != null) {
            refuse(player, refusal);
            return;
        }

        if (item.getTemplate().hasExImmediateEffect()) {
            leaveTheGround(item, picker);
            useHerb(picker, item, player);
            return;
        }
        final Party party = rule == null ? player.getParty() : null;
        if (byPet && ((party == null) || (party.getDistributionType() == PartyDistributionType.FINDERS_KEEPERS))) {
            takeIntoThePetsBag((Pet) picker, item, player);
            return;
        }

        final List<Share> shares = party == null
                ? List.of(new Share(player, item.getCount()))
                : PartyLoot.shares(party, player, item.getId(), item.getCount(), false, picker);
        if ((shares.size() == 1) && !shares.getFirst().player().getInventory().validateCapacityByItemId(item.getId())) {
            refuse(player, MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
            return;
        }
        final ViewEvent refusalByRule = rule == null ? null : rule.refusal(player, item);
        if (refusalByRule != null) {
            refuse(player, refusalByRule);
            return;
        }

        leaveTheGround(item, picker);
        if (byPet) {
            player.getPort().emit(pickedUpByPet(item));
        } else if ((rule == null) && (item.isWeapon() || item.isArmor())) {
            Replication.emit(player, announcedPickUp(player, item));
        }
        give(party == null ? ItemProcessType.PICKUP : ItemProcessType.LOOT, shares, item, picker);
        if (party != null) {
            PartyLoot.tellTheOthers(party, shares.getFirst(), item.getId(), false);
        }
        if (rule != null) {
            rule.pickedUp(player, item);
        }
    }

    /** @return {@code null} when the picker may take it */
    private static ViewEvent refusal(Player player, boolean byPet, Item item, PickUpRule rule) {
        if (!byPet && Exchanges.isOpen(player)) {
            return MessageShown.of(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
        }
        final boolean belongsToAnother = (item.getOwnerId() != 0)
                && (item.getOwnerId() != player.getObjectId())
                && !player.isInLooterParty(item.getOwnerId());
        if (belongsToAnother || !item.getDropProtection().tryPickUp(player) || (byPet && (rule != null))) {
            return failedToPickUp(item);
        }
        return null;
    }

    private static void refuse(Player player, ViewEvent refusal) {
        player.getPort().emit(ActionCancelled.INSTANCE);
        player.getPort().emit(refusal);
    }

    private static void leaveTheGround(Item item, Playable picker) {
        // Of a drop kept for its owner for a while.
        item.resetOwnerTimer();
        item.pickupMe(picker);
    }

    private static void useHerb(Playable picker, Item herb, Player player) {
        final IItemHandler handler = ItemHandler.getInstance().getHandler(herb.getEtcItem());
        if (handler == null) {
            log.warn("There is no handler for the herb {}", herb.getId());
        } else {
            handler.onItemUse(picker, herb, false);
        }
        ItemManager.destroyItem(ItemProcessType.NONE, herb, player, null);
    }

    private static void takeIntoThePetsBag(Pet pet, Item item, Player master) {
        if (!pet.getInventory().validateCapacity(item)) {
            refuse(master, MessageShown.of(MessageKey.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS));
            return;
        }
        leaveTheGround(item, pet);
        master.getPort().emit(pickedUpByPet(item));
        pet.putIntoItsBag(item);
    }

    private static void give(ItemProcessType process, List<Share> shares, Item item, Playable picker) {
        if (item.getId() == Inventory.ADENA_ID) {
            for (Share share : shares) {
                Items.grant(process, share.player(), Inventory.ADENA_ID, share.count(), picker);
            }
            ItemManager.destroyItem(process, item, picker.controller(), null);
            return;
        }
        final Player player = shares.getFirst().player();
        player.getPort().emit(obtained(item));
        ItemTransfers.put(process, player.getInventory(), item, player, picker);
    }

    private static MessageShown obtained(Item item) {
        return item.isEnchanted() && (item.getCount() == 1)
                ? MessageShown.of(
                        MessageKey.YOU_HAVE_OBTAINED_A_S1_S2,
                        new MessageParam.Numeric(item.getEnchantLevel()),
                        new MessageParam.ItemTemplate(item.getId()))
                : Loot.obtained(item.getId(), item.getCount());
    }

    private static MessageShown pickedUpByPet(Item item) {
        final MessageParam count = new MessageParam.Numeric(item.getCount());
        final MessageParam name = new MessageParam.ItemTemplate(item.getId());
        if (item.getId() == Inventory.ADENA_ID) {
            return MessageShown.of(MessageKey.YOUR_PET_PICKED_UP_S1_ADENA, count);
        }
        if (item.isEnchanted()) {
            return MessageShown.of(
                    MessageKey.YOUR_PET_PICKED_UP_S1_S2, new MessageParam.Numeric(item.getEnchantLevel()), name);
        }
        return item.getCount() > 1
                ? MessageShown.of(MessageKey.YOUR_PET_PICKED_UP_S2_S1_S, count, name)
                : MessageShown.of(MessageKey.YOUR_PET_PICKED_UP_S1, name);
    }

    private static MessageShown failedToPickUp(Item item) {
        final MessageParam count = new MessageParam.Numeric(item.getCount());
        final MessageParam name = new MessageParam.ItemTemplate(item.getId());
        if (item.getId() == Inventory.ADENA_ID) {
            return MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S1_ADENA, count);
        }
        return item.getCount() > 1
                ? MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S2_S1_S, name, count)
                : MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S1, name);
    }

    private static MessageShown announcedPickUp(Player player, Item item) {
        final MessageParam who =
                new MessageParam.PlayerName(player.getAppearance().getVisibleName());
        final MessageParam name = new MessageParam.ItemTemplate(item.getId());
        return item.isEnchanted()
                ? MessageShown.of(
                        MessageKey.ATTENTION_C1_HAS_PICKED_UP_S2_S3,
                        who,
                        new MessageParam.Numeric(item.getEnchantLevel()),
                        name)
                : MessageShown.of(MessageKey.ATTENTION_C1_HAS_PICKED_UP_S2, who, name);
    }

    private static int scatter() {
        return ClockBridge.random().nextInt(2 * SCATTER) - SCATTER;
    }
}
