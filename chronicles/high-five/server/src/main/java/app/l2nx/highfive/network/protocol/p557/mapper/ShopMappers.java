/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.protocol.game.p557.serverpackets.SExBuySellList;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class ShopMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;

    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ShopOffersShown.class, this::offers).sizeHint(LIST_SIZE_HINT),
                shared(ShopSellListShown.class, this::sellList).sizeHint(LIST_SIZE_HINT));
    }

    private SExBuySellList offers(ShopOffersShown event) {
        return SExBuySellList.Buy.builder()
                .adena(event.adena())
                .listId(event.listId())
                .usedSlots(event.usedSlots())
                .total(event.listed())
                .products(event.offers().stream()
                        .map(offer -> new SExBuySellList.Product(items.item(view(offer)), offer.price()))
                        .toList())
                .build();
    }

    // No item exists yet, so its template stands for the handle, as in High Five.
    private static ItemView view(ShopOffersShown.Offer offer) {
        return ItemView.builder()
                .handle(offer.itemTemplateId())
                .itemTemplateId(offer.itemTemplateId())
                .count(offer.count())
                .enchantOptions(List.of())
                .build();
    }

    private SExBuySellList sellList(ShopSellListShown event) {
        final List<ShopSellListShown.Row> refund = event.refund();
        return SExBuySellList.Sell.builder()
                .usedSlots(event.usedSlots())
                .items(event.items().stream()
                        .map(row -> new SExBuySellList.Product(items.item(row.item()), row.price()))
                        .toList())
                .refunds(IntStream.range(0, refund.size())
                        .mapToObj(position -> refund(refund.get(position), position))
                        .toList())
                .done(event.afterDeal())
                .build();
    }

    private SExBuySellList.Refund refund(ShopSellListShown.Row row, int position) {
        return new SExBuySellList.Refund(items.item(row.item()), position, row.price());
    }
}
