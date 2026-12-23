/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.trade.view.BuyListEditorShown;
import app.l2nx.highfive.trade.view.BuyListShown;
import app.l2nx.highfive.trade.view.PricedItem;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import app.l2nx.highfive.trade.view.SellListShown;
import app.l2nx.highfive.trade.view.StoreSignShown;
import app.l2nx.protocol.game.p557.wire.OfferedItem;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreBuyList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreBuyManageList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreManageList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreSign;
import app.l2nx.protocol.game.p557.wire.StoreItem;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class StoreMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;

    private final ItemData templates;
    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SellListShown.class, this::sellList).sizeHint(LIST_SIZE_HINT),
                shared(BuyListShown.class, this::buyList).sizeHint(LIST_SIZE_HINT),
                shared(SellListEditorShown.class, this::sellListEditor).sizeHint(LIST_SIZE_HINT),
                shared(BuyListEditorShown.class, this::buyListEditor).sizeHint(LIST_SIZE_HINT),
                shared(StoreSignShown.class, StoreMappers::sign));
    }

    private SPrivateStoreList sellList(SellListShown event) {
        return SPrivateStoreList.builder()
                .ownerId(event.ownerHandle())
                .soldAsAWhole(event.soldAsAWhole())
                .adena(event.adena())
                .items(priced(event.items()))
                .build();
    }

    private SPrivateStoreBuyList buyList(BuyListShown event) {
        return SPrivateStoreBuyList.builder()
                .ownerId(event.ownerHandle())
                .adena(event.adena())
                .rows(event.items().stream()
                        .map(row -> SPrivateStoreBuyList.Row.builder()
                                .item(items.item(row.item()))
                                .price(row.price())
                                .referencePrice(referencePrice(row.item()))
                                .wanted(row.wanted())
                                .build())
                        .toList())
                .build();
    }

    private List<SPrivateStoreManageList> sellListEditor(SellListEditorShown event) {
        return List.of(
                SPrivateStoreManageList.Header.builder()
                        .ownerId(event.ownerHandle())
                        .soldAsAWhole(event.soldAsAWhole())
                        .adena(event.adena())
                        .onSale(priced(event.onSale()))
                        .offered(event.notOnSale().size())
                        .build(),
                new SPrivateStoreManageList.Page(offered(event.notOnSale())));
    }

    private List<SPrivateStoreBuyManageList> buyListEditor(BuyListEditorShown event) {
        return List.of(
                SPrivateStoreBuyManageList.Header.builder()
                        .ownerId(event.ownerHandle())
                        .adena(event.adena())
                        .asked(priced(event.asked()))
                        .offered(event.carried().size())
                        .build(),
                new SPrivateStoreBuyManageList.Page(offered(event.carried())));
    }

    private static SPrivateStoreSign sign(StoreSignShown event) {
        return SPrivateStoreSign.builder()
                .kind(
                        switch (event.kind()) {
                            case SELL -> SPrivateStoreSign.Kind.SELL;
                            case PACKAGE_SELL -> SPrivateStoreSign.Kind.PACKAGE_SELL;
                            case BUY -> SPrivateStoreSign.Kind.BUY;
                            case MANUFACTURE -> SPrivateStoreSign.Kind.WORKSHOP;
                            default -> throw new IllegalArgumentException("A sign of " + event.kind());
                        })
                .ownerId(event.ownerHandle())
                .title(event.title())
                .build();
    }

    private List<StoreItem> priced(List<PricedItem> rows) {
        return rows.stream()
                .map(row -> new StoreItem(items.item(row.item()), row.price(), referencePrice(row.item())))
                .toList();
    }

    private List<OfferedItem> offered(List<ItemView> views) {
        return views.stream()
                .map(item -> new OfferedItem(items.item(item), referencePrice(item)))
                .toList();
    }

    /** What the client compares a price with: twice the price of the item's data, as in High Five. */
    private long referencePrice(ItemView item) {
        final ItemTemplate template = templates.getTemplate(item.itemTemplateId());
        return (template == null) ? 0 : template.getReferencePrice() * 2L;
    }
}
