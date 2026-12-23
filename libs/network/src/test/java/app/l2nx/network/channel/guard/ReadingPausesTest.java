/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import app.l2nx.network.channel.guard.ReadingPauses.Pause;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollIoHandler;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReadingPausesTest {
    private final EmbeddedChannel channel = new EmbeddedChannel();

    @ParameterizedTest(name = "{0} ends before {1}")
    @CsvSource({"RATE_LIMIT, BACKLOG", "BACKLOG, RATE_LIMIT"})
    void resume_shouldReadOn_onlyWhenTheLastPauseIsOver(Pause first, Pause last) {
        ReadingPauses.pause(channel, Pause.RATE_LIMIT);
        ReadingPauses.pause(channel, Pause.BACKLOG);

        ReadingPauses.resume(channel, first);
        assertThat(channel.config().isAutoRead()).isFalse();
        ReadingPauses.resume(channel, first);
        assertThat(channel.config().isAutoRead()).as("ended twice").isFalse();
        ReadingPauses.resume(channel, last);

        assertThat(channel.config().isAutoRead()).isTrue();
    }

    @Test
    void resume_shouldNotReadOn_whenTheServerGoesDown() {
        ReadingPauses.pause(channel, Pause.BACKLOG);
        ReadingPauses.pause(channel, Pause.SHUTDOWN);

        ReadingPauses.resume(channel, Pause.BACKLOG);

        assertThat(channel.config().isAutoRead()).isFalse();
    }

    /** On a real socket: a channel that is not read may not hear of the end, so the pause must not hide it for good. */
    @ParameterizedTest(name = "epoll {0}")
    @ValueSource(booleans = {false, true})
    @Timeout(10)
    void resume_shouldFindOutThatTheClientHasHungUp_whileNobodyRead(boolean epoll) throws Exception {
        assumeTrue(!epoll || Epoll.isAvailable(), "epoll is on Linux only");
        final BlockingQueue<Channel> accepted = new ArrayBlockingQueue<>(1);
        final EventLoopGroup group =
                new MultiThreadIoEventLoopGroup(1, epoll ? EpollIoHandler.newFactory() : NioIoHandler.newFactory());
        try {
            final Channel server = new ServerBootstrap()
                    .group(group)
                    .channel(epoll ? EpollServerSocketChannel.class : NioServerSocketChannel.class)
                    .childHandler(new ChannelInboundHandlerAdapter() {
                        @Override
                        public void channelActive(ChannelHandlerContext ctx) {
                            ReadingPauses.pause(ctx.channel(), Pause.BACKLOG);
                            accepted.add(ctx.channel());
                        }
                    })
                    .bind(InetAddress.getLoopbackAddress(), 0)
                    .sync()
                    .channel();
            new Socket(InetAddress.getLoopbackAddress(), ((InetSocketAddress) server.localAddress()).getPort()).close();

            final Channel client = accepted.take();
            client.eventLoop()
                    .submit(() -> ReadingPauses.resume(client, Pause.BACKLOG))
                    .sync();

            assertThat(client.closeFuture().await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            group.shutdownGracefully(0, 0, TimeUnit.SECONDS).sync();
        }
    }
}
