/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.protocol.game.p557.serverpackets.SExBuySellList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShopMappersTest {
    private static final int RING_ID = 0x71;

    private final ItemData templates = mock(ItemData.class);
    private final P557Items items = new P557Items(templates);

    @Test
    void windows_shouldShowThePricesAndTheRefundByPosition() {
        when(templates.getTemplate(RING_ID))
                .thenReturn(new EtcItem(new StatSet(Map.of("item_id", RING_ID, "name", "Ring", "price", 100))));
        final ItemView rings = ItemView.builder()
                .handle(7)
                .itemTemplateId(RING_ID)
                .count(3)
                .enchantOptions(List.of())
                .build();
        final ShopSellListShown.Row row = new ShopSellListShown.Row(rings, 50);

        assertThat(packet(new ShopSellListShown(5, List.of(row), List.of(row, row), true)))
                .isEqualTo(new SExBuySellList.Sell(
                        5,
                        List.of(new SExBuySellList.Product(items.item(rings), 50)),
                        List.of(
                                new SExBuySellList.Refund(items.item(rings), 0, 50),
                                new SExBuySellList.Refund(items.item(rings), 1, 50)),
                        true));
        assertThat(packet(new ShopOffersShown(9, 70, 5, 2, List.of(new ShopOffersShown.Offer(RING_ID, 3, 130)))))
                .isEqualTo(new SExBuySellList.Buy(
                        70,
                        9,
                        5,
                        2,
                        List.of(new SExBuySellList.Product(
                                items.item(rings.toBuilder().handle(RING_ID).build()), 130))));
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(new ShopMappers(items).rows(), event);
    }
}
