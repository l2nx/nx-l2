/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListSell;
import app.l2nx.highfive.trade.PrivateStores;

/** The windows in which the owner fills the list of a private store. */
public final class PrivateStoreWindows {
    private PrivateStoreWindows() {}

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
            player.sendPacket(SystemMessageId.YOU_CANNOT_OPEN_A_PRIVATE_STORE_HERE);
        }
        player.sendPacket(ActionFailed.STATIC_PACKET);
    }
}
