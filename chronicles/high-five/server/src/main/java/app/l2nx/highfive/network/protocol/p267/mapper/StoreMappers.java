/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPrivateStoreSetWholeMsg;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreListSell;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListSell;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreMsgBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreMsgSell;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopMsg;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StoreEntry;
import app.l2nx.highfive.trade.view.BuyListEditorShown;
import app.l2nx.highfive.trade.view.BuyListShown;
import app.l2nx.highfive.trade.view.PricedItem;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import app.l2nx.highfive.trade.view.SellListShown;
import app.l2nx.highfive.trade.view.StoreSignShown;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class StoreMappers implements P267Table {
    private static final int IN_A_LIST = 0;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        SellListShown.class,
                        event -> new PrivateStoreListSell(
                                event.ownerHandle(), event.soldAsAWhole(), event.adena(), entries(event.items()))),
                shared(
                        BuyListShown.class,
                        event -> new PrivateStoreListBuy(
                                event.ownerHandle(),
                                event.adena(),
                                event.items().stream()
                                        .map(row -> new StoreEntry(info(row.item()), row.price(), row.wanted()))
                                        .toList())),
                shared(
                        SellListEditorShown.class,
                        event -> new PrivateStoreManageListSell(
                                event.ownerHandle(),
                                event.soldAsAWhole(),
                                event.adena(),
                                infos(event.notOnSale()),
                                entries(event.onSale()))),
                shared(
                        BuyListEditorShown.class,
                        event -> new PrivateStoreManageListBuy(
                                event.ownerHandle(), event.adena(), infos(event.carried()), entries(event.asked()))),
                shared(StoreSignShown.class, StoreMappers::sign));
    }

    private static ServerPacket sign(StoreSignShown event) {
        return switch (event.kind()) {
            case SELL -> new PrivateStoreMsgSell(event.ownerHandle(), event.title());
            case PACKAGE_SELL -> new ExPrivateStoreSetWholeMsg(event.ownerHandle(), event.title());
            case BUY -> new PrivateStoreMsgBuy(event.ownerHandle(), event.title());
            case MANUFACTURE -> new RecipeShopMsg(event.ownerHandle(), event.title());
            default -> throw new IllegalArgumentException("A sign of " + event.kind());
        };
    }

    private List<StoreEntry> entries(List<PricedItem> rows) {
        return rows.stream()
                .map(row ->
                        new StoreEntry(info(row.item()), row.price(), row.item().count()))
                .toList();
    }

    private List<ItemInfo> infos(List<ItemView> views) {
        return views.stream().map(this::info).toList();
    }

    private ItemInfo info(ItemView item) {
        return new ItemInfo(item, items.getTemplate(item.itemTemplateId()), IN_A_LIST);
    }
}
