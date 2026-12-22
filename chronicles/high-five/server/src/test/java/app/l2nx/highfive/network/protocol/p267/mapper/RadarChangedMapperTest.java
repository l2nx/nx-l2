/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.RadarChanged.Change;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RadarChangedMapperTest {
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "ARROW_SHOWN, 0000000001000000",
        "ARROW_REMOVED, 0100000001000000",
        "FLAG_SHOWN, 0000000002000000",
        "FLAGS_REMOVED, 0200000002000000"
    })
    void map_shouldWriteTheActionAndTheKindOfMark(Change change, String expected) {
        final RadarChanged event =
                RadarChanged.builder().change(change).x(7).y(8).z(9).build();

        final ByteBuf frame = new P267Mappers(List.of(), List.of(new MessageMappers(null, null)))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            assertThat(HexFormat.of().formatHex(ByteBufUtil.getBytes(frame, 2, frame.readableBytes() - 2)))
                    .isEqualTo("f1" + expected + "070000000800000009000000");
        } finally {
            frame.release();
        }
    }
}
