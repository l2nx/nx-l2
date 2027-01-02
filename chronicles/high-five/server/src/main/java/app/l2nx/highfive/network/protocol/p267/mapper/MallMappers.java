/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrBuyProduct;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrGamePoint;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrProductInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrProductList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrRecentProductList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExItemAuctionInfoPacket;
import app.l2nx.highfive.shop.view.GamePointsShown;
import app.l2nx.highfive.shop.view.MallProductShown;
import app.l2nx.highfive.shop.view.MallProductsShown;
import app.l2nx.highfive.shop.view.MallPurchaseEnded;
import app.l2nx.highfive.shop.view.RecentMallProductsShown;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The item mall and the auction of items. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class MallMappers implements P267Table {
    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(GamePointsShown.class, ExBrGamePoint::new),
                shared(MallProductsShown.class, ExBrProductList::new),
                shared(MallProductShown.class, event -> new ExBrProductInfo(event.product())),
                shared(MallPurchaseEnded.class, ExBrBuyProduct::new),
                shared(RecentMallProductsShown.class, ExBrRecentProductList::new),
                shared(ItemAuctionShown.class, event -> new ExItemAuctionInfoPacket(event, items)));
    }
}
