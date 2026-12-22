/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * A full buffer is dropped before the socket: the score holds a frame's share of the buffer allocation, but no system
 * call.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
public class OutboundBufferBenchmark {
    @Param({"16", "45", "440"})
    private int payload;

    @Param({"none", "game"})
    private String cipher;

    private EmbeddedChannel channel;
    private OutboundBuffer buffer;
    private ByteBuf shared;

    @Setup
    public void setUp() {
        channel = TestChannels.embedded(new Drop(), new ChannelOutboundHandlerAdapter());
        buffer = new OutboundBuffer(cipher(), NetworkMetrics.noop(), new AtomicLong(), Duration.ofMillis(25));
        buffer.bind(channel.pipeline().lastContext());
        shared = Frames.allocate(ByteBufAllocator.DEFAULT, payload).writeZero(payload);
        // The first frame of a keyed connection is the clear key packet, which switches the cipher on.
        buffer.append(shared);
    }

    @TearDown
    public void tearDown() {
        buffer.release();
        shared.release();
        channel.finishAndReleaseAll();
    }

    @Benchmark
    public void append() {
        buffer.append(shared);
    }

    private FrameCipher cipher() {
        return switch (cipher) {
            case "none" -> FrameCipher.NONE;
            case "game" -> {
                final GameFrameCipher game = GameFrameCipher.server();
                game.setKey(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});
                yield game;
            }
            default -> throw new IllegalArgumentException(cipher);
        };
    }

    private static final class Drop extends ChannelOutboundHandlerAdapter {
        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
            ((ByteBuf) msg).release();
        }
    }
}
