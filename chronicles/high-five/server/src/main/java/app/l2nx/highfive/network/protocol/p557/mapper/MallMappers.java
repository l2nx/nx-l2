/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.shop.view.GamePointsShown;
import app.l2nx.highfive.shop.view.MallProduct;
import app.l2nx.highfive.shop.view.MallProductShown;
import app.l2nx.highfive.shop.view.MallProductsShown;
import app.l2nx.highfive.shop.view.MallPurchaseEnded;
import app.l2nx.highfive.shop.view.RecentMallProductsShown;
import app.l2nx.protocol.game.p557.wire.BrProduct;
import app.l2nx.protocol.game.p557.wire.SExBrBuyProductAck;
import app.l2nx.protocol.game.p557.wire.SExBrNotifyGamePoint;
import app.l2nx.protocol.game.p557.wire.SExBrProductInfoAck;
import app.l2nx.protocol.game.p557.wire.SExBrProductListAck;
import app.l2nx.protocol.game.p557.wire.SExBrRecentProductAck;
import app.l2nx.protocol.game.p557.wire.SExItemAuctionInfo;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The item mall and the auction of items. Fields as in {@code p267}; no real client confirms these packets. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class MallMappers implements P557Table {
    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(GamePointsShown.class, event -> new SExBrNotifyGamePoint(event.playerHandle(), event.points())),
                shared(
                        MallProductsShown.class,
                        event -> new SExBrProductListAck(event.products().stream()
                                .map(product -> product(product, mark(product.category())))
                                .toList())),
                shared(MallProductShown.class, MallMappers::details),
                shared(MallPurchaseEnded.class, MallMappers::purchase),
                shared(
                        RecentMallProductsShown.class,
                        event -> new SExBrRecentProductAck(event.products().stream()
                                .map(product -> product(product, 0))
                                .toList())),
                shared(ItemAuctionShown.class, this::auction));
    }

    private static BrProduct product(MallProduct product, int mark) {
        return new BrProduct(product.id(), product.category(), product.price(), mark);
    }

    private static int mark(int category) {
        return switch (category) {
            case 6 -> 1;
            case 7 -> 2;
            case 8 -> 3;
            default -> 0;
        };
    }

    private static SExBrProductInfoAck details(MallProductShown event) {
        return SExBrProductInfoAck.builder()
                .id(event.id())
                .price(event.price())
                .itemTemplateId(event.itemTemplateId())
                .count(event.count())
                .weight(event.weight())
                .tradable(event.tradable())
                .build();
    }

    private static SExBrBuyProductAck purchase(MallPurchaseEnded event) {
        return new SExBrBuyProductAck(
                switch (event.result()) {
                    case BOUGHT -> 1;
                    case NOT_ENOUGH_POINTS -> -1;
                    case NO_SUCH_PRODUCT -> -2;
                    case NO_ROOM -> -4;
                    // The buyer is in a wrong state for it.
                    case TOO_FAST -> -9;
                });
    }

    private SExItemAuctionInfo auction(ItemAuctionShown event) {
        return SExItemAuctionInfo.builder()
                .opened(!event.refreshed())
                .auctioneerId(event.auctioneerId())
                .price(event.price())
                .secondsLeft((int) event.timeLeft().toSeconds())
                .item(items.item(event.item()))
                .next(
                        event.next() == null
                                ? null
                                : new SExItemAuctionInfo.Next(
                                        event.next().price(),
                                        (int) event.next().start().getEpochSecond(),
                                        items.item(event.next().item())))
                .build();
    }
}
