/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.codec;

import app.l2nx.network.bootstrap.L2Pipeline;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.concurrent.TimeUnit;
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
import org.openjdk.jmh.infra.Blackhole;

/**
 * Inbound cost per read of {@code framesPerRead} chat-shaped frames: framing, in-place XOR, a bounded string read. The XOR
 * writes into the frames, so every read gets a copy of them and the key they were made with.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class FrameDecodeBenchmark {
    private static final String LINE = "hello world, this is a typical chat line";
    private static final byte[] KEY = new byte[16];

    @Param({"1", "16"})
    private int framesPerRead;

    private EmbeddedChannel channel;
    private GameFrameCipher cipher;
    private ByteBuf batch;
    private Blackhole sink;
    private String text;

    @Setup
    public void setUp(Blackhole blackhole) {
        sink = blackhole;
        cipher = GameFrameCipher.client();
        cipher.setKey(KEY);
        channel = new EmbeddedChannel(
                L2Pipeline.frameDecoder(16 * 1024), new CipherDecoder(cipher), new ChannelInboundHandlerAdapter() {
                    @Override
                    public void channelRead(ChannelHandlerContext ctx, Object msg) {
                        final ByteBuf frame = (ByteBuf) msg;
                        frame.readUnsignedByte();
                        text = Wire.readString(frame, 2_048);
                        sink.consume(text);
                        sink.consume(frame.readIntLE());
                        frame.release();
                    }
                });
        final GameFrameCipher sender = GameFrameCipher.server();
        sender.setKey(KEY);
        // The first frame after that, the one that tells the key, goes out as it is.
        sender.encrypt(Unpooled.buffer(1).writeByte(0), 0, 1);
        batch = PooledByteBufAllocator.DEFAULT.buffer();
        for (int i = 0; i < framesPerRead; i++) {
            final int start = batch.writerIndex();
            batch.writeShortLE(0).writeByte(0x49);
            Wire.writeString(batch, LINE);
            batch.writeIntLE(0);
            batch.setShortLE(start, batch.writerIndex() - start);
            sender.encrypt(batch, start + 2, batch.writerIndex() - start - 2);
        }
        decode();
        if (!LINE.equals(text)) {
            throw new IllegalStateException("Read " + text);
        }
    }

    @TearDown
    public void tearDown() {
        batch.release();
        channel.finishAndReleaseAll();
    }

    @Benchmark
    public void decode() {
        cipher.setKey(KEY);
        channel.writeInbound(batch.copy());
    }
}
