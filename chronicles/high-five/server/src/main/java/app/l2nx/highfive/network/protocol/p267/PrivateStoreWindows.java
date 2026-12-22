/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreListSell;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListSell;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreDealRefused;
import app.l2nx.highfive.trade.StoreDeals;
import app.l2nx.highfive.trade.StoreList;
import app.l2nx.highfive.trade.StoreLists;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The windows of a private store: the owner fills the list in one, a customer reads it in the other. */
@Component
public class PrivateStoreWindows {
    @EventListener
    void on(StoreDealRefused refused) {
        showList(refused.customer(), refused.owner());
    }

    /** Nothing when the store has closed. */
    public static void showList(Player customer, Player owner) {
        switch (PrivateStores.kindOf(owner)) {
            case SELL, PACKAGE_SELL -> showItemsOnSale(customer, owner);
            case BUY -> customer.sendPacket(new PrivateStoreListBuy(customer, owner));
            default -> {}
        }
    }

    private static void showItemsOnSale(Player customer, Player owner) {
        if (BuffSales.isOpen(owner)) {
            SellBuffsManager.getInstance().sendBuffMenu(customer, owner, 0);
            return;
        }
        StoreLists.trimToInventory(owner);
        final StoreList list = StoreLists.sellListOf(owner);
        StoreDeals.closeIfEmpty(owner, list);
        if (!list.isEmpty()) {
            StoreLists.shownTo(customer, owner);
            customer.sendPacket(new PrivateStoreListSell(customer, owner));
        }
    }

    public static void openBuyList(Player player) {
        if (!PrivateStores.mayOpen(player)) {
            refuse(player);
            return;
        }
        switch (PrivateStores.kindOf(player)) {
            case BUY, BUY_MANAGE -> PrivateStores.close(player);
            default -> {}
        }
        if (!PrivateStores.isOpen(player)) {
            player.standUp();
            PrivateStores.open(player, PrivateStoreType.BUY_MANAGE);
            player.sendPacket(new PrivateStoreManageListBuy(player));
        }
    }

    public static void openSellList(Player player, boolean isPackageSale) {
        if (!PrivateStores.mayOpen(player)) {
            // The sell button also closes a store that could not be opened here any more.
            if (PrivateStores.isOpen(player) && !player.isAlikeDead()) {
                PrivateStores.close(player);
                player.standUp();
                return;
            }
            refuse(player);
            return;
        }
        switch (PrivateStores.kindOf(player)) {
            case SELL, SELL_MANAGE, PACKAGE_SELL -> PrivateStores.close(player);
            default -> {}
        }
        if (!PrivateStores.isOpen(player)) {
            player.standUp();
            PrivateStores.open(player, PrivateStoreType.SELL_MANAGE);
            player.sendPacket(new PrivateStoreManageListSell(player, isPackageSale));
        }
    }

    private static void refuse(Player player) {
        if (player.isInsideZone(ZoneId.NO_STORE)) {
            player.tell(MessageKey.PRIVATE_STORE_NOT_HERE);
        }
        player.tell(ActionCancelled.INSTANCE);
    }
}
