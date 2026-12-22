/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    @ParameterizedTest(name = "{0} lines are {1} pages")
    @CsvSource({"0, 1", "40, 1", "41, 2"})
    void multisell_shouldBeCutIntoPages(int lines, int pages) {
        final MultisellOffer offer = MultisellOffer.builder()
                .entryId(100_000)
                .price(List.of())
                .products(List.of())
                .build();

        final List<String> frames = frames(new MultisellShown(9, Collections.nCopies(lines, offer)));

        assertThat(frames).hasSize(pages);
        assertThat(frames.getLast())
                .startsWith("d0" + "09000000" + "0" + pages + "000000" + "01000000" + "28000000"
                        + (lines == 41 ? "01000000" : lines == 0 ? "00000000" : "28000000"));
        if (pages == 2) {
            assertThat(frames.getFirst())
                    .startsWith("d0" + "09000000" + "01000000" + "00000000" + "28000000" + "28000000");
        }
    }

    /** The attack element of a plain good is 0, of an item without attributes -2. */
    @Test
    void multisell_shouldShowTheLookOfTheItemOfThePlayer() {
        final MultisellGood plain =
                MultisellGood.builder().itemTemplateId(RING_ID).count(2).build();
        final MultisellGood own = plain.toBuilder()
                .enchantLevel(4)
                .like(ItemView.builder()
                        .itemTemplateId(RING_ID)
                        .enchantLevel(4)
                        .augmentation(new Augmentation(7, 8))
                        .enchantOptions(List.of())
                        .build())
                .build();
        final MultisellOffer offer = MultisellOffer.builder()
                .entryId(100_004)
                .price(List.of(own))
                .products(List.of(plain))
                .build();

        assertThat(frame(new MultisellShown(9, List.of(offer))))
                .endsWith("0100" + "0100"
                        + "71000000" + "00000000" + "0500" + "0200000000000000" + "00".repeat(26)
                        + "71000000" + "0500" + "0200000000000000" + "0400" + "07000800" + "00000000" + "feff"
                        + "00".repeat(14));
    }

    @Test
    void multisell_shouldNamePointsByTheirNumber() {
        final MultisellGood fame =
                MultisellGood.builder().points(Points.FAME).count(3).build();
        final MultisellOffer offer = MultisellOffer.builder()
                .entryId(100_000)
                .stackable(true)
                .price(List.of(fame))
                .products(List.of(fame))
                .build();

        assertThat(frame(new MultisellShown(9, List.of(offer))))
                .endsWith("0100" + "0100" + "d4feffff" + "00000000" + "ffff" + "0300000000000000" + "00".repeat(26)
                        + "d4feffff" + "ffff" + "0300000000000000" + "00".repeat(26));
    }

    private String frame(ViewEvent event) {
        return frames(event).getFirst();
    }

    private List<String> frames(ViewEvent event) {
        final List<ByteBuf> frames = new P267Mappers(List.of(), List.of(new ShopMappers(templates)))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);
        try {
            return frames.stream()
                    .map(frame -> ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2))
                    .toList();
        } finally {
            frames.forEach(ByteBuf::release);
        }
    }
}
