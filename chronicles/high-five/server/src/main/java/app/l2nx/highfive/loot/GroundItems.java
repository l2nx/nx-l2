/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.loot;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.EventMonster;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LyingItems;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyLoot;
import app.l2nx.highfive.party.PartyLoot.Share;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** The way of an item onto the ground and off it. */
@Slf4j
public final class GroundItems {
    private static final int PLAYER_SCATTER = 25;
    private static final int ABOVE_THE_GROUND = 20;
    private static final int NPC_SCATTER = 70;
    private static final long LOOTER_ALONE_MILLIS = 15_000;

    private GroundItems() {}

    /**
     * So that nobody fills the world, or a place that others pass through.
     *
     * @return what to tell the owner, who may lay nothing more down there; {@code null} when it may
     */
    public static ServerText refusalOf(Player owner, int x, int y, int z) {
        WorldPartition.assertOwner();
        final Location place = Geo.reachable(owner, x, y, z);
        if (isOver(GeneralConfig.MAX_DROPPED_ITEMS_PER_PLAYER, LyingItems.of(owner.getCharacterId()) + 1)) {
            return ServerText.TOO_MUCH_ON_THE_GROUND;
        }
        final WorldRegion region = World.findRegion(place.getX(), place.getY(), place.getZ());
        return isOver(
                        GeneralConfig.MAX_DROPPED_ITEMS_PER_REGION,
                        LyingItems.at(region, Parting.instanceAround(owner)) + 1)
                ? ServerText.TOO_MUCH_IN_THIS_PLACE
                : null;
    }

    private static boolean isOver(int most, int count) {
        return (most > 0) && (count > most);
    }

    /** @return what lies there now, {@code null} when the item is not in the bag of the owner */
    public static GroundItem put(Player owner, Item item, long count, int x, int y, int z) {
        final Item out = ItemTransfers.takeOut(ItemProcessType.DROP, owner, item, count, null);
        return out == null ? null : lay(out, owner, x, y, z, true);
    }

    /**
     * What a death takes falls down beside the player, for anybody to take. It falls where no more may be laid down as well, or
     * whoever fills the place first would lose nothing; there it soon vanishes.
     *
     * @return as {@link #put}
     */
    public static GroundItem putAtTheFeet(Player owner, Item item, Creature killer) {
        final Item out = ItemTransfers.takeOut(ItemProcessType.DEATH, owner, item, item.getCount(), killer);
        if (out == null) {
            return null;
        }
        final int x = owner.getX() + scatter();
        final int y = owner.getY() + scatter();
        final int z = owner.getZ() + ABOVE_THE_GROUND;
        final boolean stays =
                CursedWeaponsManager.getInstance().isCursed(out.getId()) || (refusalOf(owner, x, y, z) == null);
        final GroundItem laid = lay(out, owner, x, y, z, stays);
        tellDropped(owner, out.getId());
        if (!stays && (GeneralConfig.AUTODESTROY_ITEM_AFTER > 0)) {
            owner.tell(ServerTextShown.builder(ServerText.DROPPED_ITEM_VANISHES)
                    .number(Math.ceilDiv(GeneralConfig.AUTODESTROY_ITEM_AFTER, 60))
                    .build());
        }
        return laid;
    }

    /**
     * For loot the bag has no room for: it never was in it, so it vanishes as what a monster drops. The others may not take it
     * at once. Only for what nobody has paid for: it may lie there after the pass.
     */
    static void createAtTheFeet(Player owner, ItemTemplate template, long count, WorldObject from) {
        final long each = template.isStackable() ? count : 1;
        for (long put = 0; put < count; put += each) {
            MassWork.run(MassWork.Kind.LOOT, owner, () -> {
                final Item item = ItemManager.createItem(ItemProcessType.DROP, template.getId(), each, owner, from);
                item.setEnchantLevel(template.getDefaultEnchantLevel());
                final GroundItem laid = GroundItem.layLoot(
                        item,
                        owner,
                        owner.getX() + scatter(),
                        owner.getY() + scatter(),
                        owner.getZ() + ABOVE_THE_GROUND);
                laid.getDropProtection().protect(owner);
                ItemsAutoDestroyTaskManager.getInstance().add(laid);
            });
        }
        tellDropped(owner, template.getId());
    }

    private static void tellDropped(Player owner, int itemTemplateId) {
        owner.getPort()
                .emit(MessageShown.of(MessageKey.YOU_HAVE_DROPPED_S1, new MessageParam.ItemTemplate(itemTemplateId)));
    }

    /** @param stays unless the settings let what players drop vanish too */
    private static GroundItem lay(Item item, Player owner, int x, int y, int z, boolean stays) {
        final GroundItem laid = GroundItem.lay(item, owner, x, y, z);
        final boolean mayBeDestroyed = !stays
                || (GeneralConfig.DESTROY_DROPPED_PLAYER_ITEM
                        && (!item.isEquipable() || GeneralConfig.DESTROY_EQUIPABLE_PLAYER_ITEM));
        if (mayBeDestroyed) {
            ItemsAutoDestroyTaskManager.getInstance().add(laid);
        }
        laid.setSparedByAutoDestroy(!mayBeDestroyed);
        return laid;
    }

    /**
     * What a killed NPC leaves lies around it, for a while only for the killer and its party.
     *
     * @param killer {@code null} for everybody at once
     * @return the last one of several, {@code null} when there is no such item
     */
    public static GroundItem drop(Npc npc, Creature killer, int itemTemplateId, long count) {
        GroundItem laid = null;
        final Looter looter = looterOf(npc, killer, itemTemplateId);
        for (long left = pieces(npc, itemTemplateId, count); left > 0; left--) {
            laid = dropPiece(npc, killer, looter, itemTemplateId, count);
        }
        return laid;
    }

    /** As {@link #drop}, but what the pass has no time for lies there later. */
    public static void dropInPortions(Npc npc, Creature killer, int itemTemplateId, long count) {
        final Looter looter = looterOf(npc, killer, itemTemplateId);
        for (long left = pieces(npc, itemTemplateId, count); left > 0; left--) {
            MassWork.run(MassWork.Kind.LOOT, () -> dropPiece(npc, killer, looter, itemTemplateId, count));
        }
    }

    private static long pieces(Npc npc, int itemTemplateId, long count) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemTemplateId);
        if (template == null) {
            log.error("There is no item {} for {} to drop", itemTemplateId, npc);
            return 0;
        }
        final boolean apart = !template.isStackable() && GeneralConfig.MULTIPLE_ITEM_DROP;
        return apart ? count : Math.min(count, 1);
    }

    private static GroundItem dropPiece(Npc npc, Creature killer, Looter looter, int itemTemplateId, long count) {
        final GroundItem laid = dropAt(
                npc,
                killer,
                looter,
                itemTemplateId,
                count,
                npc.getX() + scatter(NPC_SCATTER),
                npc.getY() + scatter(NPC_SCATTER),
                npc.getZ() + ABOVE_THE_GROUND);
        if (killer != null) {
            laid.getDropProtection().protect(killer);
        }
        ItemsAutoDestroyTaskManager.getInstance().add(laid);
        return laid;
    }

    /** At a place of its own, without the protection and the auto destroy of {@link #drop}. */
    public static GroundItem dropAt(Npc npc, Creature killer, int itemTemplateId, long count, int x, int y, int z) {
        return dropAt(npc, killer, looterOf(npc, killer, itemTemplateId), itemTemplateId, count, x, y, z);
    }

    private static GroundItem dropAt(
            Npc npc, Creature killer, Looter looter, int itemTemplateId, long count, int x, int y, int z) {
        final Item item = ItemManager.createItem(ItemProcessType.LOOT, itemTemplateId, count, killer, npc);
        final GroundItem laid = GroundItem.lay(item, npc, x, y, z);
        if (looter != null) {
            laid.leaveToLooter(looter.handle(), looter.aloneMillis());
        }
        if (npc instanceof GrandBoss) {
            laid.setLeftByAnEpic();
        }
        return laid;
    }

    private record Looter(int handle, long aloneMillis) {}

    /** @return {@code null} when everybody may take it at once */
    private static Looter looterOf(Npc npc, Creature killer, int itemTemplateId) {
        if (GameSettings.LOOT.get().auto().items().contains(itemTemplateId)) {
            return null;
        }
        if ((npc instanceof Attackable raid) && raid.isRaid()) {
            final CommandChannel channel = raid.getFirstCommandChannelAttacked();
            return (channel != null) && !GameSettings.LOOT.get().auto().raids()
                    ? new Looter(
                            channel.getLeaderObjectId(),
                            GameSettings.LOOT.get().raidRights().lasts().toMillis())
                    : null;
        }
        final boolean leftToTheKiller = (killer != null)
                && (!GameSettings.LOOT.get().auto().monsters()
                        || ((npc instanceof EventMonster monster) && monster.eventDropOnGround()));
        return leftToTheKiller ? new Looter(killer.getObjectId(), LOOTER_ALONE_MILLIS) : null;
    }

    /**
     * What is refused stays where it lies. The pick up is one save: what is gained commits with whoever put the item
     * down, who holds its row while it lies there. A fresh drop has neither row nor holder.
     */
    public static void take(Playable picker, GroundItem ground) {
        WorldPartition.assertOwner();
        // Timers of a stopping server still play for those who left theirs to auto-play.
        if (WorldPartition.writeBehind().isLastSaves()) {
            return;
        }

        final PickUpRule rule = PickUpRules.of(ground.getId());
        // More may change with the pick up: a cursed weapon keeps the karma of who takes it,
        // and the ticket of a mercenary ends its hire.
        if ((rule != null)
                || ItemHolding.hasHolderOrRow(ground.item())
                || (MercTicketManager.getInstance().getTicketCastleId(ground.getId()) > 0)) {
            WorldPartition.writeBehind().move(() -> {
                ItemHolding.link(ground.item().getHolder(), null);
                take(picker, ground, rule);
            });
        } else {
            take(picker, ground, null);
        }
    }

    private static void take(Playable picker, GroundItem ground, PickUpRule rule) {
        final Item item = ground.item();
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

        if (!ground.isSpawned() || MercTicketManager.getInstance().isSpent(ground)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }
        final ViewEvent refusal = refusal(player, byPet, ground, rule);
        if (refusal != null) {
            refuse(player, refusal);
            return;
        }

        if (item.getTemplate().hasExImmediateEffect()) {
            ground.pickUp(picker);
            useHerb(picker, item, player);
            return;
        }
        final Party party = rule == null ? player.getParty() : null;
        if (byPet && ((party == null) || (party.getDistributionType() == PartyDistributionType.FINDERS_KEEPERS))) {
            takeIntoThePetsBag((Pet) picker, ground, player);
            return;
        }

        final List<Share> shares = party == null
                ? List.of(new Share(player, item.getCount()))
                : PartyLoot.shares(party, player, item.getId(), item.getCount(), false, picker);
        if (shares.isEmpty()) {
            // Everybody has been told why.
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }
        if ((shares.size() == 1) && !hasRoomForAdena(shares.getFirst().player().getInventory(), item)) {
            refuse(player, MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
            return;
        }
        if ((shares.size() == 1) && !shares.getFirst().player().getInventory().validateCapacityByItemId(item.getId())) {
            refuse(player, MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
            return;
        }
        final ViewEvent refusalByRule = rule == null ? null : rule.refusal(player, item);
        if (refusalByRule != null) {
            refuse(player, refusalByRule);
            return;
        }

        ground.pickUp(picker);
        if (byPet) {
            player.getPort().emit(pickedUpByPet(item));
        } else if ((rule == null) && (item.isWeapon() || item.isArmor())) {
            Replication.emit(player, announcedPickUp(player, item));
        }
        give(party == null ? ItemProcessType.PICKUP : ItemProcessType.LOOT, shares, item, picker);
        if (ground.isLeftByAnEpic()) {
            shares.forEach(share -> Loot.storeAtOnce(share.player()));
        }
        if (party != null) {
            PartyLoot.tellTheOthers(party, shares.getFirst(), item.getId(), false);
        }
        if (rule != null) {
            rule.pickedUp(player, item);
        }
    }

    /** @return {@code null} when the picker may take it */
    private static ViewEvent refusal(Player player, boolean byPet, GroundItem ground, PickUpRule rule) {
        if (!byPet && Exchanges.isOpen(player)) {
            return MessageShown.of(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
        }
        final int looter = ground.lootOwner();
        final boolean belongsToAnother =
                (looter != 0) && (looter != player.getObjectId()) && !player.isInLooterParty(looter);
        if (belongsToAnother || !ground.getDropProtection().tryPickUp(player) || (byPet && (rule != null))) {
            return failedToPickUp(ground.item());
        }
        return null;
    }

    private static void refuse(Player player, ViewEvent refusal) {
        player.getPort().emit(ActionCancelled.INSTANCE);
        player.getPort().emit(refusal);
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

    /** What does not fit would be lost. */
    private static boolean hasRoomForAdena(ItemContainer bag, Item item) {
        return (item.getId() != Inventory.ADENA_ID) || bag.hasRoomForAdena(item.getCount());
    }

    private static void takeIntoThePetsBag(Pet pet, GroundItem ground, Player master) {
        final Item item = ground.item();
        if (!pet.getInventory().validateCapacity(item)) {
            refuse(master, MessageShown.of(MessageKey.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS));
            return;
        }
        if (!hasRoomForAdena(pet.getInventory(), item)) {
            refuse(master, MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
            return;
        }
        ground.pickUp(pet);
        master.getPort().emit(pickedUpByPet(item));
        ItemTransfers.put(ItemProcessType.PICKUP, pet.getInventory(), item, master, pet);
        if (ground.isLeftByAnEpic()) {
            Loot.storeAtOnce(master);
        }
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

    private static int scatter(int limit) {
        return ClockBridge.random().nextInt((2 * limit) + 1) - limit;
    }

    private static int scatter() {
        return ClockBridge.random().nextInt(2 * PLAYER_SCATTER) - PLAYER_SCATTER;
    }
}
