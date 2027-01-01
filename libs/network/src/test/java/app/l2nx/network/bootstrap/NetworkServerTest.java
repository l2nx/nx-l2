/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.PipelineNames;
import app.l2nx.network.channel.TailExceptionHandler;
import app.l2nx.network.channel.guard.ConnectionLimiter;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.config.Transport;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.transport.NetworkEventLoops;
import app.l2nx.network.transport.TransportResolver;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.group.ChannelGroupFuture;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.util.concurrent.GlobalEventExecutor;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

class NetworkServerTest {
    private final NetworkProperties properties = NetworkProperties.defaults().toBuilder()
            .transport(Transport.NIO)
            .workerThreads(1)
            .connectionsPerIp(1)
            .shutdownQuietPeriod(Duration.ZERO)
            .shutdownTimeout(Duration.ofSeconds(2))
            .build();
    private final NetworkEventLoops loops = new NetworkEventLoops(properties, TransportResolver.nativeAvailability());
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final NetworkMetrics metrics = new NetworkMetrics(registry);
    private NetworkServer server;
    private NetworkServer second;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
        if (second != null) {
            second.close();
        }
        loops.close();
    }

    @Test
    void bind_shouldEchoFramesThroughTheStandardPipeline() throws Exception {
        server = bind();

        try (Socket socket = new Socket(
                InetAddress.getLoopbackAddress(), server.localAddress().getPort())) {
            final OutputStream out = socket.getOutputStream();
            out.write(new byte[] {5, 0, 1, 2, 3});
            out.flush();

            final byte[] actual = new byte[5];
            new DataInputStream(socket.getInputStream()).readFully(actual);

            assertThat(actual).containsExactly(5, 0, 1, 2, 3);
            assertThat(registry.get("l2nx.network.connections").gauge().value()).isEqualTo(1.0);
        }
    }

    @Test
    void bind_shouldRejectSecondConnectionFromSameAddress_whenLimitIsOne() throws Exception {
        server = bind();
        final int port = server.localAddress().getPort();

        try (Socket first = new Socket(InetAddress.getLoopbackAddress(), port);
                Socket second = new Socket(InetAddress.getLoopbackAddress(), port)) {
            assertThat(second.getInputStream().read()).isEqualTo(-1);
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "connections-per-ip")
                            .counter()
                            .count())
                    .isEqualTo(1.0);
            assertThat(first.isClosed()).isFalse();
        }
    }

    @Nested
    class StopAccepting {
        @Test
        void stopAccepting_shouldStopListening() {
            server = bind();
            assertThat(server.isListening()).isTrue();

            server.stopAccepting(properties.shutdownTimeout());

            assertThat(server.isListening()).isFalse();
        }
    }

    @Nested
    class StopReading {
        @Test
        void stopReading_shouldStopReadingOnAConnection_whoseInitializationFinishesAfterIt() throws Exception {
            final CountDownLatch initializing = new CountDownLatch(1);
            final CountDownLatch release = new CountDownLatch(1);
            server = bind(channel -> {
                initializing.countDown();
                await(release);
                echoPipeline(channel);
            });

            try (Socket socket = connect()) {
                assertThat(initializing.await(5, TimeUnit.SECONDS)).isTrue();

                server.stopReading();
                release.countDown();

                awaitClients(1);
                final Channel channel = server.clients().iterator().next();
                // Seen in the group while its initializer may still run; a task behind it on the loop runs after.
                channel.eventLoop().submit(() -> {}).sync();
                assertThat(channel.config().isAutoRead()).isFalse();
            }
        }
    }

    @Nested
    class Close {
        @Test
        void close_shouldDeliverEachFarewell_beforeTheConnectionCloses() throws Exception {
            server = bind();

            try (Socket socket = connect()) {
                awaitClients(1);

                server.close(
                        channel -> OutboundQueue.of(channel)
                                .sendAndClose(
                                        Frames.allocate(channel.alloc(), 1).writeByte(0x20)),
                        properties.shutdownTimeout());

                final DataInputStream in = new DataInputStream(socket.getInputStream());
                final byte[] actual = new byte[3];
                in.readFully(actual);
                assertThat(actual).containsExactly(3, 0, 0x20);
                assertThat(in.read()).as("closed after the farewell").isEqualTo(-1);
            }
        }

        @Test
        void close_shouldCloseTheRest_whenAFarewellNeverCloses() throws Exception {
            server = bind();

            try (Socket socket = connect()) {
                awaitClients(1);

                server.close(channel -> {}, properties.shutdownTimeout());

                assertThat(socket.getInputStream().read()).isEqualTo(-1);
            }
            // The group drops a channel on its event loop, after the peer has seen the close.
            awaitClients(0);
        }

        @Test
        void close_shouldGiveTheFarewellsAndTheForcedCloseOneWait() {
            final List<String> steps = new CopyOnWriteArrayList<>();
            server = bindWithAClientWhoStays(steps);

            server.close(channel -> steps.add("farewell"), Duration.ofMillis(200));

            assertThat(steps).containsExactly("farewell", "wait for the clients", "no time left for the forced close");
        }

        @Test
        void close_shouldSendTheFarewellsOfEveryServerFirst_andWaitForThemTogether() {
            final List<String> steps = new CopyOnWriteArrayList<>();
            server = bindWithAClientWhoStays(steps);
            second = bindWithAClientWhoStays(steps);

            NetworkServer.close(List.of(server, second), channel -> steps.add("farewell"), Duration.ofMillis(200));

            assertThat(steps)
                    .containsExactly(
                            "farewell",
                            "farewell",
                            "wait for the clients",
                            "no time left for the forced close",
                            "no time left for the clients",
                            "no time left for the forced close");
        }

        @Test
        void close_shouldCloseAConnection_whoseInitializationFinishesAfterTheClose() throws Exception {
            final CountDownLatch initializing = new CountDownLatch(1);
            final CountDownLatch release = new CountDownLatch(1);
            server = bind(channel -> {
                initializing.countDown();
                await(release);
                echoPipeline(channel);
            });

            try (Socket socket = connect()) {
                assertThat(initializing.await(5, TimeUnit.SECONDS)).isTrue();

                server.close(channel -> {}, properties.shutdownTimeout());
                release.countDown();

                assertThat(socket.getInputStream().read()).isEqualTo(-1);
            }
        }
    }

    /**
     * Each wait for its client runs out. What a wait was given is told instead of measured: a busy machine makes every wait longer, but the
     * first one always uses up the whole budget.
     */
    private NetworkServer bindWithAClientWhoStays(List<String> steps) {
        final Channel client = mock(Channel.class);
        try (MockedConstruction<DefaultChannelGroup> ignored =
                mockConstruction(DefaultChannelGroup.class, (group, _) -> {
                    final ChannelGroupFuture leaving = runsOut(steps, "the clients");
                    final ChannelGroupFuture closing = runsOut(steps, "the forced close");
                    when(group.newCloseFuture()).thenReturn(leaving);
                    when(group.close()).thenReturn(closing);
                    doAnswer(call -> {
                                call.<Consumer<Channel>>getArgument(0).accept(client);
                                return null;
                            })
                            .when(group)
                            .forEach(any());
                })) {
            return bind();
        }
    }

    private static ChannelGroupFuture runsOut(List<String> steps, String what) {
        final ChannelGroupFuture future = mock(ChannelGroupFuture.class);
        when(future.awaitUninterruptibly(anyLong())).thenAnswer(call -> {
            final long millis = call.getArgument(0);
            steps.add((millis > 0 ? "wait for " : "no time left for ") + what);
            return GlobalEventExecutor.INSTANCE.newPromise().awaitUninterruptibly(millis);
        });
        return future;
    }

    private void awaitClients(int count) throws InterruptedException {
        for (int i = 0; (i < 250) && (server.clients().size() != count); i++) {
            Thread.sleep(20);
        }
        assertThat(server.clients().size()).as("registered clients").isEqualTo(count);
    }

    private Socket connect() throws IOException {
        final Socket socket = new Socket(
                InetAddress.getLoopbackAddress(), server.localAddress().getPort());
        // A missing farewell or close fails the test instead of hanging the build.
        socket.setSoTimeout(5_000);
        return socket;
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private NetworkServer bind() {
        return bind(NetworkServerTest::echoPipeline);
    }

    private NetworkServer bind(Consumer<Channel> initializer) {
        return NetworkServer.bind(
                "echo",
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                loops,
                properties,
                metrics,
                new ConnectionLimiter(properties, address -> false),
                initializer);
    }

    private static void echoPipeline(Channel channel) {
        channel.pipeline()
                .addLast(PipelineNames.FRAME_DECODER, L2Pipeline.frameDecoder(16 * 1024))
                .addLast(
                        PipelineNames.OUTBOUND,
                        new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), Connections.metrics(channel)))
                .addLast(PipelineNames.PACKET, new SimpleChannelInboundHandler<ByteBuf>() {
                    @Override
                    protected void channelRead0(ChannelHandlerContext ctx, ByteBuf frame) {
                        final ByteBuf echo = Frames.allocate(ctx.alloc(), frame.readableBytes())
                                .writeBytes(frame);
                        OutboundQueue.of(ctx.channel()).send(echo);
                    }
                })
                .addLast(PipelineNames.TAIL, TailExceptionHandler.INSTANCE);
    }
}
