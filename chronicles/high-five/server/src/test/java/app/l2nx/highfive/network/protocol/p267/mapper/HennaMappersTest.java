/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;

class HennaMappersTest {
    private static final HennasShown EVENT = HennasShown.builder()
            .intel(1)
            .str(2)
            .con(3)
            .men(4)
            .dex(5)
            .wit(6)
            .dyes(List.of(37))
            .build();

    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new HennaMappers()));

    @Test
    void hennas_shouldBeTheSameBytesForEveryViewer() {
        final GameClient viewer = mock(GameClient.class);

        assertThat(mappers.frameVariant(EVENT, null)).isNotNull();
        assertThat(bytes(viewer))
                .isEqualTo(bytes(mock(GameClient.class)))
                .isEqualTo("e5" + "010203040506" + "03000000" + "01000000" + "25000000" + "01000000");
        verify(viewer, never()).getPlayer();
    }

    private String bytes(GameClient viewer) {
        final ByteBuf frame = mappers.serialize(EVENT, viewer, UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
