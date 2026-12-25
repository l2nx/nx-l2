/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.trade;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;

/** What a purchase from a store and a sale to it have in common. */
public final class StoreDeals {
    /** The instance id of a game master who sees the objects of every instance. */
    private static final int EVERY_INSTANCE = -1;

    private StoreDeals() {}

    /** @return {@code null} when the player may have no deal with this store now */
    public static Player ownerIfMayDeal(Player customer, int ownerHandle) {
        if (!customer.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            customer.tell(ServerText.TRADING_TOO_FAST);
            return null;
        }
        final Player owner = World.getPlayer(ownerHandle);
        if ((owner == null)
                || (owner == customer)
                || CursedHolders.isHolder(customer)
                || !customer.isInsideRadius3D(owner, Npc.INTERACTION_DISTANCE)
                || ((customer.getInstanceId() != owner.getInstanceId())
                        && (customer.getInstanceId() != EVERY_INSTANCE))) {
            customer.getPort().emit(ActionCancelled.INSTANCE);
            return null;
        }
        if (!customer.getAccessLevel().allowTransaction()) {
            customer.tell(ServerText.TRANSACTIONS_DISABLED);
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
     * @param customer the one of the two who acts
     * @return {@code null} when it is done; {@code NOT_HELD} means that the buyer lacks the adena, as the callers check the items before
     */
    public static Refusal settle(List<Line> lines, Player seller, Player buyer, Player customer) {
        final List<Transfer> deal = new ArrayList<>(lines.size() + 1);
        long price = 0;
        for (Line line : lines) {
            deal.add(Transfer.of(line.item(), line.count(), seller.getInventory(), buyer.getInventory()));
            price += line.sum();
            // Nobody holds so much. Asked at every line, so that the sum cannot overflow.
            if (price > GameSettings.ITEM.get().maxAdena()) {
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
        customer.tell(ServerText.STORE_HAS_CHANGED);
        refuse(customer, owner);
    }

    /** The customer gets the reason and the list as it is now. */
    public static void refuse(Player customer, Player owner) {
        customer.getPort().emit(ActionCancelled.INSTANCE);
        StoreWindows.showList(customer, owner);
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
