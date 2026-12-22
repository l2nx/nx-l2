/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.RecordingExecutor;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The connections of a crowd, spread over a few event loops as on a server: what the crowd is told costs the world loop an entry for each
 * event loop. With an event loop, or a port, of its own for each viewer a measurement pays for every one of them.
 *
 * <p>A viewer is in the group of its event loop only when it came into view with its connection, and frames are shared only within a pass of
 * the loop. {@link #drain()} tells whether they arrived.
 */
public final class CrowdConnections implements AutoCloseable {
    private final GameProtocolAdapter adapter;
    private final int version;
    private final List<RecordingExecutor> eventLoops;
    private final List<EmbeddedChannel> channels = new ArrayList<>();

    /** @param eventLoops a server has two for each hardware thread: 8 on a small one, 64 on one with 32 threads */
    public CrowdConnections(GameProtocolAdapter adapter, int version, int eventLoops) {
        this.adapter = adapter;
        this.version = version;
        this.eventLoops =
                Stream.generate(RecordingExecutor::new).limit(eventLoops).toList();
    }

    public GameConnection connect() {
        final EmbeddedChannel channel = TestChannels.embedded();
        final GameFrameCipher cipher = GameFrameCipher.server();
        final NetworkProperties properties = NetworkProperties.defaults();
        final NetworkMetrics metrics = NetworkMetrics.noop();
        final OutboundQueue outbound = new OutboundQueue(cipher, properties, metrics);
        // The event loop of the queue is the one a server groups by; that of an embedded channel is always its own.
        channel.pipeline().addLast(eventLoops.get(channels.size() % eventLoops.size()), outbound);
        channels.add(channel);
        final GameConnection connection = new GameConnection(channel, cipher, outbound, metrics, properties);
        connection.accept(adapter, version);
        return connection;
    }

    /**
     * The work of the event loops, to be left out of what is measured.
     *
     * @return how many connections something was written to since the last time
     */
    public int drain() {
        eventLoops.forEach(RecordingExecutor::runAll);
        int reached = 0;
        for (EmbeddedChannel channel : channels) {
            channel.runPendingTasks();
            if (!channel.outboundMessages().isEmpty()) {
                reached++;
                channel.releaseOutbound();
            }
        }
        return reached;
    }

    @Override
    public void close() {
        drain();
        channels.forEach(EmbeddedChannel::finishAndReleaseAll);
    }
}
