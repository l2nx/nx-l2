/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import org.springframework.stereotype.Component;

/** The wedding of a couple, with its price. */
@Component
public class Weddings {
    /**
     * Both pay and are married in the same commit, or nothing happens.
     *
     * @param partner the two are a couple
     * @return {@code false} when one of them cannot pay
     */
    public boolean hold(Player player, Player partner) {
        return WorldPartition.writeBehind().move(() -> {
            if (!pay(player, partner)) {
                return false;
            }
            Couples.marry(player, partner);
            return true;
        });
    }

    private static boolean pay(Player player, Player partner) {
        final int price = GameSettings.COUPLE.get().price();
        if (price == 0) {
            return true;
        }

        final List<Transfer> deal = List.of(
                Transfer.take(Inventory.ADENA_ID, price, player.getInventory()),
                Transfer.take(Inventory.ADENA_ID, price, partner.getInventory()));
        if (ItemTransfers.transfer(ItemProcessType.FEE, deal, player, partner) != null) {
            return false;
        }
        Items.tell(player, deal);
        Items.tell(partner, deal);
        return true;
    }
}
