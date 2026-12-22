/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.EventLoop;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.util.ReferenceCountUtil;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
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
 * One frame to N loopback connections. {@code sender} is what the world loop pays for it, {@code delivered} the time until
 * every server event loop wrote it.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(2)
public class OutboundHandoffBenchmark {
    public enum Fanout {
        /** A frame of its own for each connection. */
        PRIVATE,
        /** One frame, an entry of the batch per connection. */
        SHARED,
        /** One frame, an entry of the batch per event loop. */
        GROUPED
    }

    @Param({"50", "500", "2000"})
    private int connections;

    @Param({"4", "8", "24"})
    private int eventLoops;

    @Param
    private Fanout fanout;

    /** Whether a thread of its own wakes the event loops, as for the world loop. */
    @Param({"true", "false"})
    private boolean waker;

    private final ExecutorService wakes = Executors.newSingleThreadExecutor();
    private final List<OutboundQueue> queues = new CopyOnWriteArrayList<>();
    private final Map<OutboundQueue, EventLoop> eventLoopOf = new ConcurrentHashMap<>();
    private final List<OutboundGroup> groups = new ArrayList<>();
    private final List<Channel> clients = new ArrayList<>();
    private final AtomicLong written = new AtomicLong();
    private final OutboundHandoff handoff = new OutboundHandoff();
    private EventLoopGroup serverLoops;
    private EventLoopGroup clientLoops;
    private Channel server;
    private long expected;

    @Setup
    public void setUp() throws InterruptedException {
        if (waker) {
            handoff.wakeOn(wakes);
        }
        serverLoops = new MultiThreadIoEventLoopGroup(eventLoops, NioIoHandler.newFactory());
        clientLoops = new MultiThreadIoEventLoopGroup(2, NioIoHandler.newFactory());
        final NetworkMetrics metrics = NetworkMetrics.noop();
        // Each round is flushed: the benchmark compares wake-ups, not the flush rate.
        final NetworkProperties properties = NetworkProperties.defaults().toBuilder()
                .flushInterval(Duration.ofNanos(1))
                .build();
        server = new ServerBootstrap()
                .group(serverLoops)
                .channel(NioServerSocketChannel.class)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(new ChannelInitializer<>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        final OutboundQueue queue = new OutboundQueue(FrameCipher.NONE, properties, metrics);
                        ch.pipeline().addLast(new WriteCounter(written), queue);
                        eventLoopOf.put(queue, ch.eventLoop());
                        queues.add(queue);
                    }
                })
                .bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
                .sync()
                .channel();
        final Bootstrap bootstrap = new Bootstrap()
                .group(clientLoops)
                .channel(NioSocketChannel.class)
                .handler(Discard.INSTANCE);
        for (int i = 0; i < connections; i++) {
            clients.add(bootstrap.connect(server.localAddress()).sync().channel());
        }
        while (queues.size() < connections) {
            Thread.onSpinWait();
        }
        final Map<EventLoop, List<OutboundQueue>> byEventLoop = new LinkedHashMap<>();
        for (OutboundQueue queue : queues) {
            byEventLoop
                    .computeIfAbsent(eventLoopOf.get(queue), _ -> new ArrayList<>())
                    .add(queue);
        }
        byEventLoop.values().forEach(members -> groups.add(new OutboundGroup(members)));
    }

    @TearDown
    public void tearDown() throws InterruptedException {
        wakes.close();
        for (Channel client : clients) {
            client.close().sync();
        }
        server.close().sync();
        serverLoops.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
        clientLoops.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
    }

    @Benchmark
    public void sender() {
        broadcast();
    }

    @Benchmark
    public void delivered() {
        broadcast();
        awaitWritten();
    }

    @TearDown(Level.Invocation)
    public void awaitWritten() {
        while (written.get() < expected) {
            Thread.onSpinWait();
        }
    }

    private void broadcast() {
        handoff.open();
        if (fanout == Fanout.PRIVATE) {
            for (int i = 0; i < queues.size(); i++) {
                queues.get(i).send(frame(), handoff);
            }
        } else {
            final ByteBuf frame = frame();
            if (fanout == Fanout.SHARED) {
                for (int i = 0; i < queues.size(); i++) {
                    queues.get(i).send(Frames.share(frame), handoff);
                }
            } else {
                for (int i = 0; i < groups.size(); i++) {
                    groups.get(i).send(Frames.share(frame), handoff);
                }
            }
            frame.release();
        }
        handoff.wake();
        expected += queues.size();
    }

    /** 45 bytes: the average packet of a crowd fight. */
    private static ByteBuf frame() {
        return Frames.allocate(PooledByteBufAllocator.DEFAULT, 45).writeZero(45);
    }

    private static final class WriteCounter extends ChannelOutboundHandlerAdapter {
        private final AtomicLong written;

        WriteCounter(AtomicLong written) {
            this.written = written;
        }

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
            ctx.write(msg, promise);
            written.incrementAndGet();
        }
    }

    @ChannelHandler.Sharable
    private static final class Discard extends ChannelInboundHandlerAdapter {
        private static final Discard INSTANCE = new Discard();

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            ReferenceCountUtil.release(msg);
        }
    }
}
