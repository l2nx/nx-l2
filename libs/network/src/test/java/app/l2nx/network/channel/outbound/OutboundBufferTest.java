/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.codec.test.XorTestCipher;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OutboundBufferTest {
    private static final long INTERVAL = 25;

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final AtomicLong unsent = new AtomicLong();
    private final EmbeddedChannel channel = TestChannels.embedded(new ChannelInboundHandlerAdapter());

    @AfterEach
    void closeTheChannel() {
        channel.finishAndReleaseAll();
    }

    @Nested
    class Append {
        @Test
        void append_shouldSealFramesOneBehindTheOther() {
            final OutboundBuffer buffer = buffer(new XorTestCipher(1));

            append(buffer, 1, 2);
            append(buffer, 3);
            buffer.flush();

            assertThat(written()).containsExactly(4, 0, 1 ^ 0x5A, 2 ^ 0x5A, 3, 0, 3 ^ 0x5A);
        }

        @Test
        void append_shouldOnlyReadTheFrame() {
            final OutboundBuffer buffer = buffer(new XorTestCipher(1));
            final ByteBuf frame = frame(1, 2);

            buffer.append(frame);

            assertThat(frame.refCnt()).isEqualTo(1);
            assertThat(ByteBufUtil.getBytes(frame)).containsExactly(0, 0, 1, 2);
            frame.release();
            buffer.release();
        }

        @Test
        void append_shouldOpenABufferOfTheSizeTheLastFlushNeeded() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);
            append(buffer, 1);
            buffer.flush();
            assertThat(writtenCapacity()).isEqualTo(OutboundBuffer.MIN_CAPACITY);

            append(buffer, new byte[5000]);
            buffer.flush();
            channel.releaseOutbound();
            append(buffer, 1);
            buffer.flush();
            assertThat(writtenCapacity()).isEqualTo(8 * 1024);

            append(buffer, 1);
            buffer.flush();
            assertThat(writtenCapacity()).as("after a small flush").isEqualTo(OutboundBuffer.MIN_CAPACITY);
        }

        @Test
        void append_shouldKeepTheFramesBefore_whenAFrameCannotBeSealed() {
            final OutboundBuffer buffer = buffer(new XorTestCipher(8));
            final ByteBuf oversize = frame(new byte[Frames.MAX_LENGTH - Frames.HEADER]);
            append(buffer, 1);

            assertThatThrownBy(() -> buffer.append(oversize)).isInstanceOf(IllegalArgumentException.class);

            buffer.flush();
            assertThat(written()).hasSize(10).startsWith(10, 0);
            assertThat(unsent.get()).isEqualTo(-(3 + oversize.readableBytes()));
            oversize.release();
        }

        @Test
        void append_shouldSwitchTheCipherOn_whenTheFrameIsTheKeyPacket() {
            final GameFrameCipher cipher = GameFrameCipher.server();
            cipher.setKey(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});
            final OutboundBuffer buffer = buffer(cipher);
            assertThat(cipher.isEnabled()).isFalse();

            append(buffer, 0x2E);

            assertThat(cipher.isEnabled()).as("before the flush").isTrue();
            append(buffer, 5);
            buffer.flush();
            assertThat(written()).containsExactly(3, 0, 0x2E, 3, 0, 5 ^ 1);
        }

        @Test
        void append_shouldSendTheBufferAtOnce_whenItIsFull() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);
            spendFlushRate(buffer);

            append(buffer, new byte[OutboundBuffer.FULL - Frames.HEADER]);

            assertThat(written()).hasSize(OutboundBuffer.FULL);
        }
    }

    @Nested
    class Flush {
        @Test
        void flush_shouldSendAtOnce_whenTheConnectionIsUnderItsRate() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);

            for (int i = 0; i < 20; i++) {
                append(buffer, i);
                buffer.flush();
                assertThat(written()).as("flush %d", i).containsExactly(3, 0, i);
                advance(INTERVAL);
            }
        }

        @Test
        void flush_shouldWaitForTheNextSlot_whenTheBurstIsSpent() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);
            spendFlushRate(buffer);

            append(buffer, 1);
            buffer.flush();
            advance(INTERVAL - 1);
            append(buffer, 2);
            buffer.flush();
            assertThat(channel.outboundMessages()).isEmpty();
            advance(1);

            assertThat(written()).containsExactly(3, 0, 1, 3, 0, 2);
        }

        @Test
        void flush_shouldKeepTheRate_whenTheConnectionAlwaysHasFrames() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);

            for (int millis = 0; millis < 1000; millis++) {
                append(buffer, 1);
                buffer.flush();
                advance(1);
            }

            assertThat(registry.get("l2nx.network.outbound.flushes")
                            .tag("trigger", "paced")
                            .counter()
                            .count())
                    .isBetween(40.0, 40.0 + OutboundBuffer.FLUSH_BURST);
        }

        @Test
        void flush_shouldWaitAtMostOneInterval_whenFullBuffersOverdrewTheRate() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);
            for (int i = 0; i < 50; i++) {
                append(buffer, new byte[OutboundBuffer.FULL - Frames.HEADER]);
            }
            channel.releaseOutbound();

            append(buffer, 1);
            buffer.flush();
            advance(INTERVAL);

            assertThat(written()).containsExactly(3, 0, 1);
        }
    }

    @Nested
    class Release {
        @Test
        void release_shouldFreeTheOpenBuffer_whenItWaitsForItsSlot() {
            final OutboundBuffer buffer = buffer(FrameCipher.NONE);
            spendFlushRate(buffer);
            unsent.set(0);
            append(buffer, 1);
            buffer.flush();

            buffer.release();
            advance(INTERVAL);

            assertThat(channel.outboundMessages()).isEmpty();
            assertThat(unsent.get()).isEqualTo(-3);
        }
    }

    private OutboundBuffer buffer(FrameCipher cipher) {
        final OutboundBuffer buffer =
                new OutboundBuffer(cipher, new NetworkMetrics(registry), unsent, Duration.ofMillis(INTERVAL));
        final ChannelHandlerContext ctx = channel.pipeline().lastContext();
        buffer.bind(ctx);
        return buffer;
    }

    private void spendFlushRate(OutboundBuffer buffer) {
        for (int i = 0; i < OutboundBuffer.FLUSH_BURST; i++) {
            append(buffer, 0);
            buffer.flush();
        }
        channel.releaseOutbound();
    }

    private void advance(long millis) {
        channel.advanceTimeBy(millis, TimeUnit.MILLISECONDS);
        channel.runScheduledPendingTasks();
    }

    private int writtenCapacity() {
        final ByteBuf buf = channel.readOutbound();
        final int capacity = buf.capacity();
        buf.release();
        return capacity;
    }

    private byte[] written() {
        final ByteBuf buf = channel.readOutbound();
        final byte[] bytes = ByteBufUtil.getBytes(buf);
        buf.release();
        return bytes;
    }

    private static void append(OutboundBuffer buffer, int... payload) {
        final byte[] bytes = new byte[payload.length];
        for (int i = 0; i < payload.length; i++) {
            bytes[i] = (byte) payload[i];
        }
        append(buffer, bytes);
    }

    private static void append(OutboundBuffer buffer, byte[] payload) {
        final ByteBuf frame = frame(payload);
        buffer.append(frame);
        frame.release();
    }

    private static ByteBuf frame(int... payload) {
        final ByteBuf frame = Frames.allocate(UnpooledByteBufAllocator.DEFAULT, payload.length);
        for (int b : payload) {
            frame.writeByte(b);
        }
        return frame;
    }

    private static ByteBuf frame(byte[] payload) {
        return Frames.allocate(UnpooledByteBufAllocator.DEFAULT, payload.length).writeBytes(payload);
    }
}
