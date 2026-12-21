/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.codec;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.test.XorTestCipher;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.ChannelFuture;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class FrameEncoderTest {
    @Nested
    class Write {
        @Test
        void write_shouldFillLengthEncryptPayloadAndCountOnItsOwnMetrics_whenTheChannelHasNoMetricsAttribute() {
            final SimpleMeterRegistry registry = new SimpleMeterRegistry();
            final EmbeddedChannel channel =
                    new EmbeddedChannel(new FrameEncoder(new XorTestCipher(1), new NetworkMetrics(registry)));

            channel.writeOutbound(payload(channel.alloc(), 0x01, 0x02, 0x03));

            final ByteBuf actual = channel.readOutbound();
            assertThat(ByteBufUtil.getBytes(actual)).containsExactly(5, 0, 0x01 ^ 0x5A, 0x02 ^ 0x5A, 0x03 ^ 0x5A);
            actual.release();
            assertThat(registry.get("l2nx.network.bytes")
                            .tag("direction", "out")
                            .counter()
                            .count())
                    .isEqualTo(5.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void write_shouldFailThePromiseAndReleaseTheFrame_whenFrameExceedsTheLengthField() {
            final EmbeddedChannel channel =
                    TestChannels.embedded(new FrameEncoder(FrameCipher.NONE, NetworkMetrics.noop()));
            final ByteBuf frame = oversize();

            final ChannelFuture written = channel.writeOneOutbound(frame);
            channel.flushOutbound();

            assertThat(written.cause()).isInstanceOf(IllegalArgumentException.class);
            assertThat(frame.refCnt()).isZero();
            assertThat((Object) channel.readOutbound()).isNull();
            channel.finishAndReleaseAll();
        }
    }

    private static ByteBuf oversize() {
        final int payload = Frames.MAX_LENGTH - Frames.HEADER + 1;
        return Frames.allocate(UnpooledByteBufAllocator.DEFAULT, payload).writeZero(payload);
    }

    private static ByteBuf payload(ByteBufAllocator alloc, int... bytes) {
        final ByteBuf frame = Frames.allocate(alloc, bytes.length);
        for (int b : bytes) {
            frame.writeByte(b);
        }
        return frame;
    }
}
