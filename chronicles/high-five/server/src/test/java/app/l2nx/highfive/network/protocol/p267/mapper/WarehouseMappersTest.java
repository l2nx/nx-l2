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
import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.FreightReceiversShown.Receiver;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The item blocks are those of the inventory list; here the head of the window and the handle behind each item. */
class WarehouseMappersTest {
    private static final int ARROW_ID = 20_000_071;
    private static final String HANDLE = "01000010";

    private final ItemData templates = mock(ItemData.class);
    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new WarehouseMappers(templates)));
    private final List<ItemView> arrows = List.of(ItemView.builder()
            .handle(0x1000_0001)
            .itemTemplateId(ARROW_ID)
            .count(10)
            .enchantOptions(List.of())
            .build());

    @BeforeEach
    void knowTheTemplate() {
        when(templates.getTemplate(ARROW_ID))
                .thenReturn(
                        new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true))));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"OWN, 0100", "CLAN, 0400", "FREIGHT, 0100"})
    void window_shouldNameTheWarehouseTheAdenaAndTheItems(WarehouseKind kind, String type) {
        final String head = type + "4600000000000000" + "0100" + HANDLE;

        assertThat(bytes(new DepositShown(kind, 70, arrows)))
                .startsWith("41" + head)
                .endsWith(HANDLE);
        assertThat(bytes(new WithdrawalShown(kind, 70, 12, arrows)))
                .startsWith("42" + head)
                .endsWith(HANDLE);
    }

    @Test
    void freight_shouldNameTheCharacters_andWhatMayGoToTheChosenOne() {
        assertThat(bytes(new FreightReceiversShown(List.of(new Receiver(0x1000_0002, "Al")))))
                .isEqualTo("c8" + "01000000" + "02000010" + "41006c000000");
        assertThat(bytes(new SendableFreightShown(0x1000_0002, 70, arrows)))
                .startsWith("d2" + "02000010" + "4600000000000000" + "01000000" + HANDLE)
                .endsWith(HANDLE);
    }

    private String bytes(ViewEvent event) {
        final ByteBuf frame = mappers.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
