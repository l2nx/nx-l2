/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShopMappersTest {
    private static final int RING_ID = 0x71;

    private final ItemData templates = mock(ItemData.class);

    @BeforeEach
    void setUp() {
        when(templates.getTemplate(RING_ID))
                .thenReturn(new EtcItem(new StatSet(Map.of("item_id", RING_ID, "name", "Ring", "price", 100))));
    }

    @Test
    void offers_shouldBeTheFrame() {
        assertThat(frame(new ShopOffersShown(9, 70, 5, 2, List.of(new ShopOffersShown.Offer(RING_ID, 3, 130)))))
                .isEqualTo("feb700" + "00000000" + "4600000000000000" + "09000000" + "0100"
                        + "71000000" + "71000000" + "00000000" + "0300000000000000"
                        + "0500" + "0400" + "0000" + "00000000" + "0000" + "0000" + "00000000" + "ffffffff" + "f1d8ffff"
                        + "00".repeat(22) + "8200000000000000");
    }

    /** Item, count and price of the last field; a refund has its position before the price. */
    @Test
    void sellList_shouldEndWithTheRefund() {
        final ItemView rings = ItemView.builder()
                .handle(7)
                .itemTemplateId(RING_ID)
                .count(3)
                .enchantOptions(List.of())
                .build();
        final ShopSellListShown.Row row = new ShopSellListShown.Row(rings, 50);

        final String sale = frame(new ShopSellListShown(5, List.of(row), List.of(), true));
        final String refund = frame(new ShopSellListShown(5, List.of(), List.of(row, row), false));

        final String item =
                sale.substring("feb700010000000100".length(), sale.length() - "3200000000000000000001".length());
        assertThat(item).startsWith("07000000" + "71000000" + "00000000" + "0300000000000000");
        assertThat(sale).isEqualTo("feb700" + "01000000" + "0100" + item + "3200000000000000" + "0000" + "01");
        assertThat(refund)
                .isEqualTo("feb700" + "01000000" + "0000" + "0200" + item + "00000000" + "3200000000000000" + item
                        + "01000000" + "3200000000000000" + "00");
    }

    private String frame(ViewEvent event) {
        final ByteBuf frame = new P267Mappers(List.of(), List.of(new ShopMappers(templates)))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
