/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.OutboundQueue;
import app.l2nx.network.channel.PipelineNames;
import app.l2nx.network.channel.TailExceptionHandler;
import app.l2nx.network.channel.guard.ConnectionDeadlines;
import app.l2nx.network.channel.guard.IdlePolicy;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.FrameCipher;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class L2PipelineTest {
    @Nested
    class Install {
        @Test
        void install_shouldAddTheSharedHandlersInTheirOrder() {
            final EmbeddedChannel channel = new EmbeddedChannel();

            final OutboundQueue actual = L2Pipeline.install(
                    channel.pipeline(), FrameCipher.NONE, NetworkProperties.defaults(), NetworkMetrics.noop());

            assertThat(channel.pipeline().toMap().keySet())
                    .containsExactly(
                            PipelineNames.FRAME_DECODER,
                            PipelineNames.RATE_LIMIT,
                            PipelineNames.IDLE,
                            PipelineNames.IDLE_POLICY,
                            PipelineNames.CIPHER_DECODER,
                            PipelineNames.FRAME_ENCODER,
                            PipelineNames.OUTBOUND,
                            PipelineNames.DEADLINES);
            assertThat(actual).isSameAs(channel.pipeline().get(PipelineNames.OUTBOUND));
            channel.finishAndReleaseAll();
        }

        @Test
        void install_shouldCountAKeepAliveFrameAsARead_whenPinging() {
            final EmbeddedChannel channel = TestChannels.embedded();
            L2Pipeline.install(
                    channel.pipeline(), FrameCipher.NONE, NetworkProperties.defaults(), Connections.metrics(channel));
            ConnectionDeadlines.authReached(channel);
            final AtomicInteger pings = new AtomicInteger();
            IdlePolicy.startPinging(channel, pings::incrementAndGet);
            channel.runPendingTasks();

            idle(channel, 29);
            channel.writeInbound(TestChannels.frame());
            idle(channel, 29);

            assertThat(pings.get()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void install_shouldChargeAKeepAliveFrame_beforeTheCipherDecoderDropsIt() {
            final EmbeddedChannel channel = TestChannels.embedded();
            final NetworkProperties properties = NetworkProperties.defaults().toBuilder()
                    .rateLimit(NetworkProperties.defaults().rateLimit().toBuilder()
                            .packets(new NetworkProperties.PacketLimit(1, 1))
                            .build())
                    .build();
            L2Pipeline.install(channel.pipeline(), FrameCipher.NONE, properties, Connections.metrics(channel));

            channel.writeInbound(TestChannels.frame());
            channel.writeInbound(TestChannels.frame());

            assertThat(channel.config().isAutoRead()).isFalse();
            channel.finishAndReleaseAll();
        }

        private static void idle(EmbeddedChannel channel, long seconds) {
            channel.advanceTimeBy(seconds, TimeUnit.SECONDS);
            channel.runScheduledPendingTasks();
        }
    }

    @Nested
    class FrameDecoder {
        // The tail handler consumes every message that reaches it, so the read tests leave it out.
        private final EmbeddedChannel channel = TestChannels.embedded(L2Pipeline.frameDecoder(16 * 1024));
        private final EmbeddedChannel closing =
                TestChannels.embedded(L2Pipeline.frameDecoder(16 * 1024), TailExceptionHandler.INSTANCE);

        @Test
        void decode_shouldJoinFragmentedFrame() {
            final ByteBuf frame = TestChannels.frame(1, 2, 3, 4);

            channel.writeInbound(frame.readRetainedSlice(3));
            assertThat((Object) channel.readInbound()).isNull();
            channel.writeInbound(frame.readRetainedSlice(3));
            frame.release();

            final ByteBuf actual = channel.readInbound();
            assertThat(ByteBufUtil.getBytes(actual)).containsExactly(1, 2, 3, 4);
            actual.release();
            assertThat(channel.finishAndReleaseAll()).isFalse();
        }

        @Test
        void decode_shouldSplitMergedFrames() {
            channel.writeInbound(Unpooled.wrappedBuffer(TestChannels.frame(9), TestChannels.frame(7, 8)));

            final ByteBuf first = channel.readInbound();
            final ByteBuf second = channel.readInbound();
            assertThat(ByteBufUtil.getBytes(first)).containsExactly(9);
            assertThat(ByteBufUtil.getBytes(second)).containsExactly(7, 8);
            first.release();
            second.release();
            channel.finishAndReleaseAll();
        }

        @Test
        void decode_shouldCloseAsMalformed_whenFrameIsOversize() {
            closing.writeInbound(Unpooled.buffer(2).writeShortLE(16 * 1024 + 1));

            assertThat(closing.isOpen()).isFalse();
            assertThat(Connections.closeReason(closing)).isEqualTo(CloseReason.MALFORMED);
            closing.finishAndReleaseAll();
        }

        @Test
        void decode_shouldCloseAsMalformed_whenLengthIsBelowHeader() {
            closing.writeInbound(Unpooled.buffer(2).writeShortLE(1));

            assertThat(closing.isOpen()).isFalse();
            assertThat(Connections.closeReason(closing)).isEqualTo(CloseReason.MALFORMED);
            closing.finishAndReleaseAll();
        }

        @Test
        void decode_shouldReturnWritableSliceOfCumulation() {
            channel.writeInbound(TestChannels.frame(5, 6));

            final ByteBuf actual = channel.readInbound();
            assertThat(actual.isReadOnly()).isFalse();
            actual.setByte(actual.readerIndex(), 0x55);
            assertThat(actual.getByte(actual.readerIndex())).isEqualTo((byte) 0x55);
            actual.release();
            channel.finishAndReleaseAll();
        }
    }
}
