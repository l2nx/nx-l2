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
package app.l2nx.highfive.freight;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.FreightReceiversShown.Receiver;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.warehouse.ItemAmount;
import java.util.ArrayList;
import java.util.List;

/** Sending items to another character of the account: whom to, what, and what is refused. */
public final class Freights {
    private Freights() {}

    public static void showReceivers(Player player) {
        player.tell(new FreightReceiversShown(FreightReceivers.of(player).entrySet().stream()
                .map(character -> new Receiver(character.getKey(), character.getValue()))
                .toList()));
    }

    public static void showSendable(Player player, int receiverHandle) {
        player.tell(new SendableFreightShown(
                receiverHandle,
                player.getAdena(),
                player.getInventory().getAvailableItems(true, true, true).stream()
                        .map(ItemViews::of)
                        .toList()));
    }

    /** The NPC of the service has been asked already. */
    public static void send(Player player, int receiverHandle, List<ItemAmount> items) {
        if (!FreightReceivers.of(player).containsKey(receiverHandle)) {
            player.tell(MessageKey.THAT_CHARACTER_DOES_NOT_EXIST);
            return;
        }
        // As at a warehouse: the item to enchant could leave the inventory.
        if (EnchantWindows.isScrollOpen(player)) {
            EnchantWindows.cancelScroll(player);
            return;
        }
        if (Exchanges.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
            return;
        }
        if (!GameSettings.KARMA.get().usesWarehouses() && (Karma.of(player) > 0)) {
            player.tell(ServerText.CANNOT_USE_WAREHOUSE_WHILE_CHAOTIC);
            return;
        }

        // A receiver in the world is counted against its freight here; an offline one by the transaction.
        final Player receiver = World.getPlayer(receiverHandle);
        final List<ItemHolder> sent = new ArrayList<>(items.size());
        long adena = player.getAdena();
        int slots = 0;
        for (ItemAmount amount : items) {
            final Item item = player.checkItemManipulation(amount.itemHandle(), amount.count(), "freight");
            if ((item == null) || !item.isFreightable() || item.isEquipped()) {
                player.tell(MessageKey.INCORRECT_ITEM_COUNT);
                return;
            }
            if (item.getId() == Inventory.ADENA_ID) {
                adena -= amount.count();
            }
            if (!item.isStackable()
                    || ((receiver != null) && (receiver.getFreight().getItemByItemId(item.getId()) == null))) {
                slots++;
            }
            sent.add(new ItemHolder(amount.itemHandle(), amount.count()));
        }
        if ((receiver != null) && !receiver.getFreight().validateCapacity(slots)) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return;
        }
        final long fee = (long) items.size() * PlayerConfig.ALT_FREIGHT_PRICE;
        if (adena < fee) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }

        WorldFreight.getInstance().send(player, receiverHandle, sent, fee, outcome -> {
            switch (outcome) {
                case SENT -> {}
                case BUSY -> player.tell(MessageKey.PLEASE_TRY_AGAIN_LATER);
                case FREIGHT_FULL -> player.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            }
        });
    }
}
