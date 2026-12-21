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
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.Frames;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class ServerPacketTest {
    private final GameClient client = mock(GameClient.class);

    @Nested
    class Serialize {
        @Test
        void serialize_shouldWriteOnceAndShareTheFrame_whenBroadcast() {
            final Probe packet = new Probe(false);
            packet.sendInBroadcast();

            final ByteBuf first = packet.serialize(client, UnpooledByteBufAllocator.DEFAULT);
            final ByteBuf second = packet.serialize(client, UnpooledByteBufAllocator.DEFAULT);

            try {
                assertThat(packet.writes).isEqualTo(1);
                assertThat(Frames.isShared(first)).isTrue();
            } finally {
                first.release();
                second.release();
                packet.releaseBroadcast();
            }
        }

        @Test
        void serialize_shouldWriteForEachRecipient_whenABroadcastPacketIsReceiverDependent() {
            final Probe packet = new Probe(true);
            packet.sendInBroadcast();

            final ByteBuf first = packet.serialize(client, UnpooledByteBufAllocator.DEFAULT);
            final ByteBuf second = packet.serialize(client, UnpooledByteBufAllocator.DEFAULT);

            try {
                assertThat(packet.writes).isEqualTo(2);
                assertThat(Frames.isShared(first)).isFalse();
                assertThat(Frames.isShared(second)).isFalse();
            } finally {
                first.release();
                second.release();
                packet.releaseBroadcast();
            }
        }
    }

    @Nested
    class Write {
        @Test
        void write_shouldCountEachDropAndLogOncePerPacketType_whenSerializationThrows() {
            final SimpleMeterRegistry registry = new SimpleMeterRegistry();
            final GameConnection connection = mock(GameConnection.class);
            when(connection.metrics()).thenReturn(new NetworkMetrics(registry));
            when(client.connection()).thenReturn(connection);
            final Logger logger = (Logger) LoggerFactory.getLogger(ServerPacket.class);
            final ListAppender<ILoggingEvent> logs = new ListAppender<>();
            logs.start();
            logger.addAppender(logs);
            try {
                assertThat(new Broken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
                assertThat(new Broken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
                assertThat(new AlsoBroken().serialize(client, UnpooledByteBufAllocator.DEFAULT))
                        .isNull();
            } finally {
                logger.detachAppender(logs);
                logs.stop();
            }

            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "serialize-error")
                            .counter()
                            .count())
                    .isEqualTo(3.0);
            assertThat(logs.list)
                    .extracting(event -> (Object) event.getArgumentArray()[0].getClass())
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

    private static final class Probe extends ServerPacket {
        private final boolean dependent;
        private int writes;

        Probe(boolean dependent) {
            this.dependent = dependent;
        }

        @Override
        protected boolean receiverDependent() {
            return dependent;
        }

        @Override
        protected void writeImpl(GameClient client, PacketWriter buffer) {
            writes++;
            buffer.writeByte(0x7F);
        }
    }
}
