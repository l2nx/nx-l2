/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.logging.RecordedLogs;
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.network.metrics.NetworkMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.UnpooledByteBufAllocator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ServerPacketTest {
    private final GameClient client = mock(GameClient.class);

    @Nested
    class Write {
        @Test
        void write_shouldCountEachDropAndLogOncePerPacketType_whenSerializationThrows() {
            final SimpleMeterRegistry registry = new SimpleMeterRegistry();
            final GameConnection connection = mock(GameConnection.class);
            when(connection.metrics()).thenReturn(new NetworkMetrics(registry));
            when(client.connection()).thenReturn(connection);
            final RecordedLogs logs = RecordedLogs.of(ServerPacket.class);
            try (logs) {
                assertThat(new Broken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
                assertThat(new Broken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
                assertThat(new AlsoBroken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
            }

            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "serialize-error")
                            .counter()
                            .count())
                    .isEqualTo(3.0);
            assertThat(logs.events())
                    .extracting(event -> (Object) event.getArgumentArray()[0].getClass())
                    .filteredOn(type -> ((Class<?>) type).getEnclosingClass() == ServerPacketTest.class)
                    .containsExactlyInAnyOrder(Broken.class, AlsoBroken.class);
        }
    }

    private static final class Broken extends ServerPacket {
        @Override
        protected void writeImpl(GameClient client, PacketWriter buffer) {
            throw new IllegalStateException("broken");
        }
    }

    private static final class AlsoBroken extends ServerPacket {
        @Override
        protected void writeImpl(GameClient client, PacketWriter buffer) {
            throw new IllegalStateException("also broken");
        }
    }
}
