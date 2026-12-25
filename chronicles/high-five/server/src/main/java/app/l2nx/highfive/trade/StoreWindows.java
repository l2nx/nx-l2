/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.view.BuyListEditorShown;
import app.l2nx.highfive.trade.view.BuyListShown;
import app.l2nx.highfive.trade.view.PricedItem;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import app.l2nx.highfive.trade.view.SellListShown;
import app.l2nx.highfive.trade.view.StoreSignShown;
import app.l2nx.highfive.trade.view.WantedItem;
import java.util.ArrayList;
import java.util.List;

/** The windows of a private store: the owner fills the list in one, a customer reads it in the other. */
public final class StoreWindows {
    private StoreWindows() {}

    /** Nothing when the store has closed, or sells buffs. */
    public static void showList(Player customer, Player owner) {
        if (BuffSales.isOpen(owner)) {
            return;
        }
        switch (PrivateStores.kindOf(owner)) {
            case SELL, PACKAGE_SELL -> showSellList(customer, owner);
            case BUY ->
                customer.tell(new BuyListShown(owner.getObjectId(), customer.getAdena(), wanted(customer, owner)));
            default -> {}
        }
    }

    private static void showSellList(Player customer, Player owner) {
        StoreLists.trimToInventory(owner);
        final StoreList list = StoreLists.sellListOf(owner);
        StoreDeals.closeIfEmpty(owner, list);
        if (!list.isEmpty()) {
            StoreLists.shownTo(customer, owner);
            customer.tell(new SellListShown(
                    owner.getObjectId(), list.isSoldAsAWhole(), customer.getAdena(), onSale(owner, list.getRows())));
        }
    }

    public static void editSellList(Player owner, boolean soldAsAWhole) {
        if (!PrivateStores.mayOpenHere(owner)) {
            // The sell button also closes a store that could not be opened here any more.
            if (PrivateStores.isOpen(owner) && !owner.isAlikeDead()) {
                PrivateStores.close(owner);
            } else {
                owner.tell(ActionCancelled.INSTANCE);
            }
            return;
        }
        switch (PrivateStores.kindOf(owner)) {
            case SELL, SELL_MANAGE, PACKAGE_SELL -> PrivateStores.close(owner);
            default -> {}
        }
        if (!PrivateStores.isOpen(owner)) {
            Postures.standUp(owner);
            PrivateStores.open(owner, PrivateStoreType.SELL_MANAGE);
            showSellEditor(owner, soldAsAWhole);
        }
    }

    public static void editBuyList(Player owner) {
        if (!PrivateStores.mayOpenHere(owner)) {
            owner.tell(ActionCancelled.INSTANCE);
            return;
        }
        switch (PrivateStores.kindOf(owner)) {
            case BUY, BUY_MANAGE -> PrivateStores.close(owner);
            default -> {}
        }
        if (!PrivateStores.isOpen(owner)) {
            Postures.standUp(owner);
            PrivateStores.open(owner, PrivateStoreType.BUY_MANAGE);
            showBuyEditor(owner);
        }
    }

    public static void showSellEditor(Player owner, boolean soldAsAWhole) {
        StoreLists.trimToInventory(owner);
        final StoreList list = StoreLists.sellListOf(owner);
        // A worn item for example would only be refused.
        final List<StoreRow> again = list.getRows().stream()
                .filter(row -> StoreLists.sellableBy(owner, row.itemHandle()) != null)
                .toList();
        owner.tell(new SellListEditorShown(
                owner.getObjectId(), soldAsAWhole, owner.getAdena(), notOnSale(owner, list), onSale(owner, again)));
    }

    public static void showBuyEditor(Player owner) {
        owner.tell(new BuyListEditorShown(
                owner.getObjectId(),
                owner.getAdena(),
                owner.getInventory().getUniqueItems(false, true, true).stream()
                        .map(ItemViews::of)
                        .toList(),
                StoreLists.buyListOf(owner).getRows().stream()
                        .map(row -> new PricedItem(template(row, row.count()), row.price()))
                        .toList()));
    }

    /** Nothing without a store, or while the owner still fills the list. */
    public static void showSign(Player owner, List<Player> viewers) {
        final StoreSignShown sign = signOf(owner);
        if (sign != null) {
            Replication.tell(owner, viewers, sign);
        }
    }

    /** @return {@code null} when there is none, or it is that of a workshop */
    public static StoreSignShown signOf(Player owner) {
        final PrivateStoreType kind = PrivateStores.kindOf(owner);
        return switch (kind) {
            case SELL, PACKAGE_SELL ->
                new StoreSignShown(
                        owner.getObjectId(), kind, StoreLists.sellListOf(owner).getTitle());
            case BUY ->
                new StoreSignShown(
                        owner.getObjectId(), kind, StoreLists.buyListOf(owner).getTitle());
            default -> null;
        };
    }

    /** Only of a list that has just been trimmed to the inventory. */
    private static List<PricedItem> onSale(Player owner, List<StoreRow> rows) {
        final PlayerInventory inventory = owner.getInventory();
        return rows.stream()
                .map(row -> new PricedItem(
                        view(inventory.getItemIncludingPending(row.itemHandle()), row.count()), row.price()))
                .toList();
    }

    private static List<ItemView> notOnSale(Player owner, StoreList list) {
        final List<ItemView> items = new ArrayList<>();
        for (Item item : owner.getInventory().getAvailableItems(false, false, false)) {
            final StoreRow row = list.rowOfItem(item.getObjectId());
            final long left = item.getCount() - (row == null ? 0 : row.count());
            if (left > 0) {
                items.add(view(item, left));
            }
        }
        return items;
    }

    private static List<WantedItem> wanted(Player customer, Player owner) {
        return StoreLists.buyListOf(owner).getRows().stream()
                .map(row -> {
                    final Item held = StoreLists.firstToSell(customer, row.itemTemplateId());
                    final ItemView item =
                            held == null ? template(row, 0) : view(held, Math.min(row.count(), held.getCount()));
                    return new WantedItem(item, row.price(), row.count());
                })
                .toList();
    }

    private static ItemView view(Item item, long count) {
        return ItemViews.of(item).toBuilder().count(count).build();
    }

    private static ItemView template(StoreRow row, long count) {
        return ItemView.builder()
                .itemTemplateId(row.itemTemplateId())
                .count(count)
                .enchantOptions(List.of())
                .build();
    }
}
