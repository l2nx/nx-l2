/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.DomainEvents;
import java.util.ArrayList;
import java.util.List;

/** What a purchase from a store and a sale to it have in common. */
public final class StoreDeals {
    /** The instance id of a game master who sees the objects of every instance. */
    private static final int EVERY_INSTANCE = -1;

    private StoreDeals() {}

    /** @return {@code null} when the player may have no deal with this store now */
    public static Player ownerIfMayDeal(Player customer, int ownerHandle) {
        if (!customer.getClient().getFloodProtectors().canPerformTransaction()) {
            customer.sendMessage("You are trading too fast.");
            return null;
        }
        final Player owner = World.getPlayer(ownerHandle);
        if ((owner == null)
                || (owner == customer)
                || customer.isCursedWeaponEquipped()
                || !customer.isInsideRadius3D(owner, Npc.INTERACTION_DISTANCE)
                || ((customer.getInstanceId() != owner.getInstanceId())
                        && (customer.getInstanceId() != EVERY_INSTANCE))) {
            customer.getPort().emit(ActionCancelled.INSTANCE);
            return null;
        }
        if (!customer.getAccessLevel().allowTransaction()) {
            customer.sendMessage("Transactions are disabled for your Access Level.");
            customer.getPort().emit(ActionCancelled.INSTANCE);
            return null;
        }
        return owner;
    }

    /** One line of a deal: so many of an item for so much each. */
    public record Line(StoreRow row, Item item, long count) {
        long sum() {
            return count * row.price();
        }
    }

    /**
     * All lines and their price, or nothing.
     *
     * @param customer the one of the two who acts: the audit of game masters goes by them
     * @return {@code null} when it is done; {@code NOT_HELD} is always the adena of the buyer when the items were checked before
     */
    public static Refusal settle(List<Line> lines, Player seller, Player buyer, Player customer) {
        final List<Transfer> deal = new ArrayList<>(lines.size() + 1);
        long price = 0;
        for (Line line : lines) {
            deal.add(Transfer.of(line.item(), line.count(), seller.getInventory(), buyer.getInventory()));
            price += line.sum();
            // Nobody holds so much. Asked at every line, so that the sum cannot overflow.
            if (price > PlayerConfig.MAX_ADENA) {
                return Refusal.NOT_HELD;
            }
        }
        if (price > 0) {
            deal.add(Transfer.move(Inventory.ADENA_ID, price, buyer.getInventory(), seller.getInventory()));
        }
        return ItemTransfers.transfer(ItemProcessType.TRANSFER, deal, customer, customer == seller ? buyer : seller);
    }

    /** Takes what was dealt off the list and tells both. */
    public static void finish(List<Line> lines, StoreList list, Player seller, Player buyer) {
        for (Line line : lines) {
            list.take(line.row(), line.count());
            seller.getPort().emit(purchased(line, buyer, MessageKey.C1_PURCHASED_S3_S2_S, MessageKey.C1_PURCHASED_S2));
            buyer.getPort()
                    .emit(purchased(
                            line,
                            seller,
                            MessageKey.YOU_HAVE_PURCHASED_S3_S2_S_FROM_C1,
                            MessageKey.YOU_HAVE_PURCHASED_S2_FROM_C1));
        }
    }

    /** For a customer whose list is not the one of the store any more; the store may even have closed. */
    public static void refuseAnOldList(Player customer, Player owner) {
        customer.sendMessage("The store has changed. Please look at the list again.");
        refuse(customer, owner);
    }

    /** The customer gets the reason and the list as it is now. */
    public static void refuse(Player customer, Player owner) {
        customer.getPort().emit(ActionCancelled.INSTANCE);
        DomainEvents.publish(new StoreDealRefused(customer, owner));
    }

    public static void closeIfEmpty(Player owner, StoreList list) {
        if (list.isEmpty()) {
            PrivateStores.close(owner);
            owner.broadcastUserInfo();
        }
    }

    private static MessageShown purchased(Line line, Player other, MessageKey several, MessageKey one) {
        final int template = line.row().itemTemplateId();
        return line.item().isStackable()
                ? MessageShown.builder(several)
                        .text(other.getName())
                        .item(template)
                        .number(line.count())
                        .build()
                : MessageShown.builder(one).text(other.getName()).item(template).build();
    }
}
