/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.OfflineStores;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import java.util.ArrayList;
import java.util.List;

/** Fills the lists of a store without the checks of its owner's window. */
public final class StoreTestObjects {
    private StoreTestObjects() {}

    public static void putOnSale(Player owner, Item item, long count, long price) {
        add(StoreLists.sellListOf(owner), new StoreRow(item.getObjectId(), item.getId(), count, price));
    }

    public static void askFor(Player owner, int itemTemplateId, long count, long price) {
        add(StoreLists.buyListOf(owner), new StoreRow(0, itemTemplateId, count, price));
    }

    /** A buying store the owner has left, its rows in the order given. */
    public static void leaveOpen(Player owner, OfflineTrade trade, List<OfflineTradeItem> rows) {
        when(owner.getCharacterId()).thenReturn(trade.characterId());
        OfflineStores.begin(owner, trade.startedAt().toEpochMilli());
        PrivateStores.open(owner, PrivateStoreType.BUY);
        StoreLists.buyListOf(owner).setTitle(trade.title());
        rows.forEach(row -> askFor(owner, row.id().targetId(), row.itemCount(), row.price()));
    }

    private static void add(StoreList list, StoreRow row) {
        final List<StoreRow> rows = new ArrayList<>(list.getRows());
        rows.add(row);
        list.fill(rows);
    }
}
