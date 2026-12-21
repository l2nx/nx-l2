/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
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
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class ServerPacketTest {
    private final GameClient client = mock(GameClient.class);

    @Nested
    class Serialize {
        @Test
        void sendTo_shouldSerializeOnce_forEveryReceiver() {
            final Probe packet = new Probe(false);

            final List<Integer> actual = sharedReferences(packet, 3);

            assertThat(packet.writes).isEqualTo(1);
            assertThat(actual).as("frames that are shared").hasSize(3).containsOnly(1);
        }

        @Test
        void sendTo_shouldSerializeForEachReceiver_whenThePacketIsReceiverDependent() {
            final Probe packet = new Probe(true);

            final List<Integer> actual = sharedReferences(packet, 2);

            assertThat(packet.writes).isEqualTo(2);
            assertThat(actual).containsOnly(0);
        }

        @Test
        void sendTo_shouldFreeTheFrame_whenAReceiverFails() {
            final Probe packet = new Probe(false);
            final List<ByteBuf> frames = new ArrayList<>();

            assertThatThrownBy(() -> packet.<WorldObject>sendTo(send -> {
                        send.accept(receiver(packet, frames));
                        throw new IllegalStateException("walk failed");
                    }))
                    .hasMessage("walk failed");
            frames.forEach(ByteBuf::release);

            assertThat(frames).allSatisfy(frame -> assertThat(frame.refCnt()).isZero());
        }

        private List<Integer> sharedReferences(Probe packet, int receivers) {
            final List<ByteBuf> frames = new ArrayList<>();
            final List<WorldObject> targets = new ArrayList<>();
            for (int i = 0; i < receivers; i++) {
                targets.add(receiver(packet, frames));
            }
            targets.add(null);

            packet.sendToAll(targets);

            final List<Integer> shared =
                    frames.stream().map(frame -> Frames.isShared(frame) ? 1 : 0).toList();
            frames.forEach(ByteBuf::release);
            return shared;
        }

        private WorldObject receiver(Probe packet, List<ByteBuf> frames) {
            final WorldObject receiver = mock(WorldObject.class);
            doAnswer(call -> frames.add(packet.serialize(client, UnpooledByteBufAllocator.DEFAULT)))
                    .when(receiver)
                    .sendPacket(packet);
            return receiver;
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
