/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.network.holders.TradeItem;
import app.l2nx.highfive.trade.StoreList;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreRow;
import java.util.ArrayList;
import java.util.List;

/** The lists of a private store as the windows of the client show them. */
final class StoreItems {
    private StoreItems() {}

    /** Only for a list that has just been trimmed to the inventory. */
    static List<TradeItem> onSale(Player owner) {
        final PlayerInventory inventory = owner.getInventory();
        return StoreLists.sellListOf(owner).getRows().stream()
                .map(row ->
                        new TradeItem(inventory.getItemIncludingPending(row.itemHandle()), row.count(), row.price()))
                .toList();
    }

    /** For the owner, who fills the list anew: without what would be refused now, a worn item for example. */
    static List<TradeItem> onSaleAgain(Player owner) {
        return onSale(owner).stream()
                .filter(item -> StoreLists.sellableBy(owner, item.getObjectId()) != null)
                .toList();
    }

    static List<TradeItem> askedFor(Player owner) {
        return StoreLists.buyListOf(owner).getRows().stream()
                .map(StoreItems::asked)
                .toList();
    }

    /** What the store asks for, each with the item of the customer that would be sold; without one the count is 0. */
    static List<TradeItem> askedFrom(Player customer, Player owner) {
        final List<TradeItem> items = new ArrayList<>();
        for (StoreRow row : StoreLists.buyListOf(owner).getRows()) {
            final TradeItem wanted = asked(row);
            final Item held = StoreLists.firstToSell(customer, row.itemTemplateId());
            if (held == null) {
                wanted.setCount(0);
            } else {
                wanted.setObjectId(held.getObjectId());
                wanted.setEnchant(held.getEnchantLevel());
                wanted.setCount(Math.min(row.count(), held.getCount()));
            }
            items.add(wanted);
        }
        return items;
    }

    /** What the owner could still put on sale. */
    static List<TradeItem> notYetOnSale(Player owner) {
        final StoreList list = StoreLists.sellListOf(owner);
        final List<TradeItem> items = new ArrayList<>();
        for (Item item : owner.getInventory().getAvailableItems(false, false, false)) {
            final StoreRow row = item.isStackable() ? list.rowOfTemplate(item.getId()) : null;
            final long left = item.getCount() - (row == null ? 0 : row.count());
            if (left > 0) {
                items.add(new TradeItem(item, left, item.getReferencePrice()));
            }
        }
        return items;
    }

    private static TradeItem asked(StoreRow row) {
        return new TradeItem(ItemData.getInstance().getTemplate(row.itemTemplateId()), row.count(), row.price());
    }
}
