/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SNetPing;
import app.l2nx.protocol.game.p557.serverpackets.SServerClose;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class P557MappersTest {
    private final UnpooledByteBufAllocator alloc = new UnpooledByteBufAllocator(false);

    private List<ByteBuf> serialize(Object packets) {
        final OutboundMapper<Shown> mapper = new OutboundMapper<>() {
            @Override
            public Class<Shown> eventType() {
                return Shown.class;
            }

            @Override
            public Object map(Shown event) {
                return packets;
            }
        };
        return new P557Mappers(List.of(mapper)).serialize(new Shown(), mock(GameClient.class), alloc);
    }

    @Nested
    class Serialize {
        @Test
        void serialize_shouldGiveOneFramePerPacket_whenTheEventTakesSeveral() {
            final SNetPing first = new SNetPing(7);
            final List<ByteBuf> expected = List.of(
                    serialize(first).getFirst(),
                    serialize(SServerClose.INSTANCE).getFirst());

            final List<ByteBuf> actual = serialize(List.of(first, SServerClose.INSTANCE));

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void serialize_shouldReleaseTheFramesWritten_whenALaterPacketFails() {
            assertThatThrownBy(() -> serialize(List.of(SServerClose.INSTANCE, "no packet")))
                    .isInstanceOf(IllegalStateException.class);

            assertThat(alloc.metric().usedHeapMemory()).isZero();
        }
    }

    @Nested
    class Tables {
        private P557Mappers table(ViewMapping<?>... rows) {
            return new P557Mappers(List.of(), List.of(() -> List.of(rows)));
        }

        @Test
        void frameVariant_shouldFollowTheRow() {
            assertThat(table(shared(Shown.class, event -> SServerClose.INSTANCE))
                            .frameVariant(new Shown(), null))
                    .isNotNull();
            assertThat(table(perViewer(Shown.class, (event, viewer) -> SServerClose.INSTANCE))
                            .frameVariant(new Shown(), null))
                    .isNull();
        }

        @Test
        void tables_shouldFailTheStart_whenTwoRowsMapOneEvent() {
            final ViewMapping<Shown> row = shared(Shown.class, event -> SServerClose.INSTANCE);

            assertThatThrownBy(() -> table(row, row))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(Shown.class.getName());
        }
    }

    private record Shown() implements ViewEvent {}
}
