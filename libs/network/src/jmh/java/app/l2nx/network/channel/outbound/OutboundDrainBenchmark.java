/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.bootstrap.L2Pipeline;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.config.Transport;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.transport.ResolvedTransport;
import app.l2nx.network.transport.TransportResolver;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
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
 * One event loop drains frames already queued on its connections to loopback sockets; queueing them is not measured.
 * A score covers {@link #CONNECTIONS} drains: compare {@code framesPerDrain} values to split flush and frame cost.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(2)
public class OutboundDrainBenchmark {
    private static final int CONNECTIONS = 200;

    @Param({"1", "8", "22", "44"})
    private int framesPerDrain;

    /** 45 is the average packet of a crowd fight, 440 a character that comes into sight. */
    @Param({"45", "440"})
    private int payload;

    private final List<OutboundQueue> queues = new CopyOnWriteArrayList<>();
    private final List<Channel> clients = new ArrayList<>();
    private final OutboundHandoff handoff = new OutboundHandoff();
    private EventLoopGroup serverLoop;
    private EventLoopGroup clientLoops;
    private Channel server;
    private ByteBuf shared;
    private volatile boolean spread;

    @Setup
    public void setUp() throws InterruptedException {
        final ResolvedTransport io = TransportResolver.nativeAvailability().resolve(Transport.AUTO);
        serverLoop = new MultiThreadIoEventLoopGroup(1, io.ioHandlerFactory());
        clientLoops = new MultiThreadIoEventLoopGroup(2, io.ioHandlerFactory());
        final NetworkMetrics metrics = NetworkMetrics.noop();
        server = new ServerBootstrap()
                .group(serverLoop)
                .channel(io.serverChannelClass())
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(new ChannelInitializer<>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        final GameFrameCipher cipher = GameFrameCipher.server();
                        cipher.setKey(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});
                        queues.add(L2Pipeline.install(ch.pipeline(), cipher, properties(), metrics));
                    }
                })
                .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
                .sync()
                .channel();
        final Bootstrap bootstrap = new Bootstrap()
                .group(clientLoops)
                .channel(io.socketChannelClass())
                .handler(Discard.INSTANCE);
        for (int i = 0; i < CONNECTIONS; i++) {
            clients.add(bootstrap.connect(server.localAddress()).sync().channel());
        }
        while (queues.size() < CONNECTIONS) {
            Thread.onSpinWait();
        }
        // The first frame of a connection is the clear key packet, which switches the cipher on.
        for (OutboundQueue queue : queues) {
            queue.send(Frames.allocate(ByteBufAllocator.DEFAULT, 1).writeByte(0));
        }
        awaitSent();
        shared = Frames.allocate(ByteBufAllocator.DEFAULT, payload).writeZero(payload);
    }

    /** No client sends anything and none may be closed while the benchmark runs; every drain is flushed. */
    private static NetworkProperties properties() {
        return NetworkProperties.defaults().toBuilder()
                .handshakeTimeout(Duration.ofHours(1))
                .authTimeout(Duration.ofHours(1))
                .flushInterval(Duration.ofNanos(1))
                .build();
    }

    @Setup(Level.Invocation)
    public void queueFrames() {
        handoff.open();
        for (int c = 0; c < CONNECTIONS; c++) {
            final OutboundQueue queue = queues.get(c);
            for (int f = 0; f < framesPerDrain; f++) {
                queue.send(Frames.share(shared), handoff);
            }
        }
    }

    @TearDown
    public void tearDown() throws InterruptedException {
        for (Channel client : clients) {
            client.close().sync();
        }
        server.close().sync();
        serverLoop.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
        clientLoops.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
        if (shared.refCnt() != 1) {
            throw new IllegalStateException("Frames leaked: " + shared.refCnt());
        }
        shared.release();
    }

    @Benchmark
    public void drain() {
        spread = false;
        handoff.wake();
        // Runs behind the batch: pendingBytes does not see the frames of a batch the event loop has not spread yet.
        serverLoop.execute(() -> spread = true);
        while (!spread) {
            Thread.onSpinWait();
        }
        awaitSent();
    }

    private void awaitSent() {
        for (OutboundQueue queue : queues) {
            while (queue.pendingBytes() > 0) {
                Thread.onSpinWait();
            }
        }
    }

    @ChannelHandler.Sharable
    private static final class Discard extends ChannelInboundHandlerAdapter {
        private static final Discard INSTANCE = new Discard();

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            ((ByteBuf) msg).release();
        }
    }
}
