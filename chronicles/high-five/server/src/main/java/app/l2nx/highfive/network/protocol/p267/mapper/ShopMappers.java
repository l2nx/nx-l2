/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.BuyList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MultiSellList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShopPreviewInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShopPreviewList;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.shop.view.TryOnOffersShown;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class ShopMappers implements P267Table {
    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ShopOffersShown.class, event -> new BuyList(event, items)),
                shared(ShopSellListShown.class, event -> new ExBuySellList(event, items)),
                shared(TryOnOffersShown.class, event -> new ShopPreviewList(event, items)),
                shared(TriedOnShown.class, ShopPreviewInfo::new),
                shared(MultisellShown.class, event -> MultiSellList.pages(event, items)));
    }
}
