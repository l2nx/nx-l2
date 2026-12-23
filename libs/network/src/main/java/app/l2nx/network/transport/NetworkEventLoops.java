/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.transport;

import app.l2nx.network.config.NetworkProperties;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.util.NettyRuntime;
import io.netty.util.concurrent.DefaultThreadFactory;
import io.netty.util.concurrent.Future;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/**
 * One boss thread and one worker group per process; every bootstrap of the process shares them.
 */
@Slf4j
public final class NetworkEventLoops implements AutoCloseable {
    /** A broadcast is handed to each of them, so more cost the world loop more. */
    private static final int MOST_WORKERS_BY_DEFAULT = 8;

    private final ResolvedTransport transport;
    private final EventLoopGroup boss;
    private final EventLoopGroup workers;
    private final Duration quietPeriod;
    private final Duration timeout;

    public NetworkEventLoops(NetworkProperties properties, TransportResolver resolver) {
        this(properties, resolver.resolve(properties.transport()));
        log.info(
                "Network transport {}, {} worker threads",
                transport.transport(),
                workerThreads(properties, NettyRuntime.availableProcessors()));
    }

    private NetworkEventLoops(NetworkProperties properties, ResolvedTransport transport) {
        this(
                properties,
                transport,
                new MultiThreadIoEventLoopGroup(
                        1, new DefaultThreadFactory("l2nx-net-boss"), transport.ioHandlerFactory()));
    }

    private NetworkEventLoops(NetworkProperties properties, ResolvedTransport transport, EventLoopGroup boss) {
        this(
                transport,
                boss,
                orShutDown(
                        boss,
                        () -> new MultiThreadIoEventLoopGroup(
                                workerThreads(properties, NettyRuntime.availableProcessors()),
                                new DefaultThreadFactory("l2nx-net-io"),
                                transport.ioHandlerFactory())),
                properties);
    }

    /** The other half is for the world loop, which must never wait for a processor. */
    static int workerThreads(NetworkProperties properties, int processors) {
        return properties.workerThreads() > 0
                ? properties.workerThreads()
                : Math.clamp(processors / 2, 1, MOST_WORKERS_BY_DEFAULT);
    }

    static EventLoopGroup orShutDown(EventLoopGroup boss, Supplier<EventLoopGroup> workers) {
        try {
            return workers.get();
        } catch (RuntimeException | Error e) {
            boss.shutdownGracefully(0, 0, TimeUnit.MILLISECONDS);
            throw e;
        }
    }

    NetworkEventLoops(
            ResolvedTransport transport, EventLoopGroup boss, EventLoopGroup workers, NetworkProperties properties) {
        this.transport = transport;
        this.boss = boss;
        this.workers = workers;
        quietPeriod = properties.shutdownQuietPeriod();
        timeout = properties.shutdownTimeout();
    }

    public ResolvedTransport transport() {
        return transport;
    }

    public EventLoopGroup boss() {
        return boss;
    }

    public EventLoopGroup workers() {
        return workers;
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        Future<?> bossDone = null;
        Future<?> workersDone = null;
        try {
            bossDone = shutdownGracefully(boss);
        } catch (RuntimeException e) {
            failure = e;
        }
        try {
            workersDone = shutdownGracefully(workers);
        } catch (RuntimeException e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        // The groups shut down at once, so one wait covers both: the quiet period may run up to the timeout, plus a
        // margin for the last tasks.
        final ShutdownDeadline deadline =
                ShutdownDeadline.after(quietPeriod.plus(timeout).plusSeconds(1));
        if (bossDone != null) {
            bossDone.awaitUninterruptibly(deadline.remaining().toMillis());
        }
        if (workersDone != null) {
            workersDone.awaitUninterruptibly(deadline.remaining().toMillis());
        }
        if (failure != null) {
            throw failure;
        }
    }

    private Future<?> shutdownGracefully(EventLoopGroup group) {
        return group.shutdownGracefully(quietPeriod.toMillis(), timeout.toMillis(), TimeUnit.MILLISECONDS);
    }
}
