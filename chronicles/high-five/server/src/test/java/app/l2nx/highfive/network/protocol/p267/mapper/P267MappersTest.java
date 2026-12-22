/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.wire.SSsqInfo;
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.game.p267.serverpackets.SLogoutOk;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class P267MappersTest {
    private final GameClient viewer = mock(GameClient.class);

    @ParameterizedTest(name = "{0}")
    @MethodSource("packets")
    void serialize_shouldWriteEveryFormAMapperReturns(String form, Object packet, String expected) {
        final ByteBuf frame = mappers(packet)
                .serialize(new Shown(), viewer, UnpooledByteBufAllocator.DEFAULT)
                .getFirst();

        try {
            assertThat(ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2)).isEqualTo(expected);
        } finally {
            frame.release();
        }
    }

    static Stream<Arguments> packets() {
        return Stream.of(
                Arguments.of("record of l2-protocol", SLogoutOk.INSTANCE, "84"),
                Arguments.of("record l2-protocol lacks", new SSsqInfo(257), "730101"),
                Arguments.of("existing packet class", new Existing(), "7707000000"));
    }

    @Test
    void serialize_shouldSendNothing_whenTheMapperHasNothingForTheViewer() {
        assertThat(mappers(null).serialize(new Shown(), viewer, UnpooledByteBufAllocator.DEFAULT))
                .isEmpty();
    }

    @Test
    void serialize_shouldCountTheEventAndSendNothing_whenItHasNoMapper() {
        final SimpleMeterRegistry meters = new SimpleMeterRegistry();
        final GameConnection connection = mock(GameConnection.class);
        when(connection.metrics()).thenReturn(new NetworkMetrics(meters));
        when(viewer.connection()).thenReturn(connection);

        assertThat(new P267Mappers(List.of()).serialize(new Shown(), viewer, UnpooledByteBufAllocator.DEFAULT))
                .isEmpty();
        assertThat(meters.get("l2nx.network.unsupported")
                        .tags("protocol", "p267", "direction", "out", "type", Shown.class.getName())
                        .counter()
                        .count())
                .isEqualTo(1);
    }

    @Test
    void sharesFrames_shouldFollowTheKindOfTheMapper() {
        final OutboundMapper<Shown> perViewer = new OutboundMapper<>() {
            @Override
            public Class<Shown> eventType() {
                return Shown.class;
            }

            @Override
            public Object map(Shown event, GameClient viewer) {
                return SLogoutOk.INSTANCE;
            }
        };

        assertThat(mappers(SLogoutOk.INSTANCE).sharesFrames(new Shown())).isTrue();
        assertThat(new P267Mappers(List.of(perViewer)).sharesFrames(new Shown()))
                .isFalse();
    }

    private static P267Mappers mappers(Object packet) {
        return new P267Mappers(List.of(new SharedMapper<Shown>() {
            @Override
            public Class<Shown> eventType() {
                return Shown.class;
            }

            @Override
            public Object map(Shown event) {
                return packet;
            }
        }));
    }

    private record Shown() implements ViewEvent {}

    private static final class Existing extends ServerPacket {
        @Override
        protected void writeImpl(GameClient client, PacketWriter buffer) {
            buffer.writeByte(0x77);
            buffer.writeInt(7);
        }
    }
}
