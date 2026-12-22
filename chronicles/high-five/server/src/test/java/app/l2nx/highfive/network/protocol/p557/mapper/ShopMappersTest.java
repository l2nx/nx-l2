/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExBuySellList;
import app.l2nx.protocol.game.p557.serverpackets.SMultiSellList;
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

    @Test
    void multisell_shouldShowTheLookOfTheItemOfThePlayer_andPointsByTheirNumber() {
        when(templates.getTemplate(RING_ID))
                .thenReturn(new EtcItem(new StatSet(Map.of("item_id", RING_ID, "name", "Ring", "price", 100))));
        final ItemView own = ItemView.builder()
                .itemTemplateId(RING_ID)
                .enchantLevel(4)
                .augmentation(new Augmentation(7, 8))
                .enchantOptions(List.of())
                .build();
        final MultisellOffer offer = MultisellOffer.builder()
                .entryId(100_004)
                .price(List.of(
                        MultisellGood.builder()
                                .itemTemplateId(RING_ID)
                                .count(1)
                                .enchantLevel(4)
                                .like(own)
                                .build(),
                        MultisellGood.builder().points(Points.FAME).count(3).build()))
                .products(List.of())
                .build();

        final SMultiSellList page =
                (SMultiSellList) ((List<?>) packet(new MultisellShown(9, List.of(offer)))).getFirst();

        assertThat(page.finished()).isTrue();
        assertThat(page.entries().getFirst().ingredients())
                .extracting(
                        SMultiSellList.Ingredient::itemId,
                        SMultiSellList.Ingredient::enchantLevel,
                        price ->
                                price.details() == null ? null : price.details().augmentation())
                .containsExactly(
                        tuple(RING_ID, 4, new Item.Augmentation(7, 8, 0)),
                        tuple(-300, 0, new Item.Augmentation(0, 0, 0)));
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(new ShopMappers(items).rows(), event);
    }
}
