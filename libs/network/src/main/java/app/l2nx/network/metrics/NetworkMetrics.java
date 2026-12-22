/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.metrics;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.network.metrics.model.DropReason;
import app.l2nx.network.metrics.model.FlushTrigger;
import app.l2nx.network.metrics.model.RateLimitBucket;
import app.l2nx.network.metrics.model.RateLimitOutcome;
import app.l2nx.network.transport.NetworkEventLoops;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.binder.BaseUnits;
import io.micrometer.core.instrument.binder.netty4.NettyAllocatorMetrics;
import io.micrometer.core.instrument.binder.netty4.NettyEventExecutorMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufAllocatorMetricProvider;
import io.netty.util.AttributeKey;
import io.netty.util.concurrent.EventExecutor;
import io.netty.util.concurrent.SingleThreadEventExecutor;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class NetworkMetrics {
    public static final AttributeKey<NetworkMetrics> KEY = AttributeKey.valueOf("l2nx.network.metrics");

    private final MeterRegistry registry;
    private final AtomicInteger connections = new AtomicInteger();
    private final Map<Direction, Counter> bytes = new EnumMap<>(Direction.class);
    private final Map<DropReason, Counter> dropped = new EnumMap<>(DropReason.class);
    private final Map<CloseReason, Counter> closed = new EnumMap<>(CloseReason.class);
    private final Map<RateLimitBucket, Map<RateLimitOutcome, Counter>> rateLimited =
            new EnumMap<>(RateLimitBucket.class);
    private final ClassValue<Counter> commands;
    private final ClassValue<Map<Direction, Counter>> legacyPackets;
    private final ClassValue<ViewEventCounters> viewEvents;
    private final Map<String, Counter> decodeErrors = new ConcurrentHashMap<>();
    private final Map<Unsupported, Counter> unsupportedInbound = new ConcurrentHashMap<>();
    private final ClassValue<Map<String, Counter>> unsupportedOutbound = new ClassValue<>() {
        @Override
        protected Map<String, Counter> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private final Map<EventExecutor, Counter> handoffs = new ConcurrentHashMap<>();
    private final Counter unwritable;
    private final Map<FlushTrigger, Counter> flushes = new EnumMap<>(FlushTrigger.class);

    public NetworkMetrics(MeterRegistry registry) {
        this.registry = registry;
        Gauge.builder("l2nx.network.connections", connections, AtomicInteger::get)
                .description("Open client and GS-link connections")
                .register(registry);
        for (Direction direction : Direction.values()) {
            bytes.put(
                    direction,
                    Counter.builder("l2nx.network.bytes")
                            .baseUnit("bytes")
                            .tag("direction", direction.tag())
                            .register(registry));
        }
        for (DropReason reason : DropReason.values()) {
            dropped.put(
                    reason,
                    Counter.builder("l2nx.network.dropped")
                            .tag("reason", reason.tag())
                            .register(registry));
        }
        for (CloseReason reason : CloseReason.values()) {
            closed.put(
                    reason,
                    Counter.builder("l2nx.network.closed")
                            .tag("reason", reason.tag())
                            .register(registry));
        }
        for (RateLimitBucket bucket : RateLimitBucket.values()) {
            final Map<RateLimitOutcome, Counter> outcomes = new EnumMap<>(RateLimitOutcome.class);
            for (RateLimitOutcome outcome : RateLimitOutcome.values()) {
                outcomes.put(
                        outcome,
                        Counter.builder("l2nx.network.rate_limited")
                                .tag("bucket", bucket.tag())
                                .tag("outcome", outcome.tag())
                                .register(registry));
            }
            rateLimited.put(bucket, outcomes);
        }
        commands = new ClassValue<>() {
            @Override
            protected Counter computeValue(Class<?> type) {
                return Counter.builder("l2nx.network.commands")
                        .tag("type", type.getName())
                        .register(registry);
            }
        };
        viewEvents = new ClassValue<>() {
            @Override
            protected ViewEventCounters computeValue(Class<?> type) {
                return new ViewEventCounters(
                        Counter.builder("l2nx.network.view.events")
                                .description("View events written for a client or for all who share the bytes")
                                .tag("type", type.getName())
                                .register(registry),
                        Counter.builder("l2nx.network.view.deliveries")
                                .description("Clients a view event was sent to")
                                .tag("type", type.getName())
                                .register(registry));
            }
        };
        legacyPackets = new ClassValue<>() {
            @Override
            protected Map<Direction, Counter> computeValue(Class<?> type) {
                final Map<Direction, Counter> counters = new EnumMap<>(Direction.class);
                for (Direction direction : Direction.values()) {
                    counters.put(
                            direction,
                            Counter.builder("l2nx.network.legacy.packets")
                                    .tag("type", type.getName())
                                    .tag("direction", direction.tag())
                                    .register(registry));
                }
                return counters;
            }
        };
        unwritable = Counter.builder("l2nx.network.unwritable")
                .description("Times a connection became unwritable")
                .register(registry);
        for (FlushTrigger trigger : FlushTrigger.values()) {
            flushes.put(
                    trigger,
                    Counter.builder("l2nx.network.outbound.flushes")
                            .description(
                                    "Buffers of frames handed to a channel, one system call each unless it is slow")
                            .tag("trigger", trigger.tag())
                            .register(registry));
        }
    }

    public static NetworkMetrics noop() {
        return new NetworkMetrics(new SimpleMeterRegistry());
    }

    public void connectionOpened() {
        connections.incrementAndGet();
    }

    public void connectionClosed() {
        connections.decrementAndGet();
    }

    public int connections() {
        return connections.get();
    }

    public void bytes(Direction direction, int count) {
        bytes.get(direction).increment(count);
    }

    public void command(Class<?> type) {
        commands.get(type).increment();
    }

    public void legacyPacket(Class<?> type, Direction direction) {
        legacyPackets(type, direction, 1);
    }

    /** The event was mapped to frames: once for all who share them, otherwise once per client. */
    public void viewEventWritten(Class<?> type) {
        viewEvents.get(type).written().increment();
    }

    public void viewEventSent(Class<?> type, int clients) {
        viewEvents.get(type).sent().increment(clients);
    }

    public void legacyPackets(Class<?> type, Direction direction, int count) {
        legacyPackets.get(type).get(direction).increment(count);
    }

    /**
     * A client packet the protocol adapter cannot serve yet; its first occurrence is logged.
     *
     * @param type from the adapter's opcode table, never bytes the client sent
     */
    public void unsupportedInbound(String protocol, String type) {
        unsupportedInbound
                .computeIfAbsent(new Unsupported(protocol, type), key -> newUnsupported(key, Direction.IN))
                .increment();
    }

    /**
     * A packet or event the protocol adapter cannot send its client yet; its first occurrence is logged. Called for
     * every viewer of a broadcast, so a known type costs two lookups and no allocation.
     */
    public void unsupportedOutbound(String protocol, Class<?> type) {
        final Map<String, Counter> byProtocol = unsupportedOutbound.get(type);
        Counter counter = byProtocol.get(protocol);
        if (counter == null) {
            counter = byProtocol.computeIfAbsent(
                    protocol, id -> newUnsupported(new Unsupported(id, type.getName()), Direction.OUT));
        }
        counter.increment();
    }

    private Counter newUnsupported(Unsupported key, Direction direction) {
        log.info("Protocol {} does not support {} ({}) yet", key.protocol(), key.type(), direction.tag());
        return Counter.builder("l2nx.network.unsupported")
                .tag("protocol", key.protocol())
                .tag("direction", direction.tag())
                .tag("type", key.type())
                .register(registry);
    }

    public void decodeError(String state) {
        decodeErrors
                .computeIfAbsent(
                        state,
                        s -> Counter.builder("l2nx.network.decode.errors")
                                .tag("state", s)
                                .register(registry))
                .increment();
    }

    public void dropped(DropReason reason) {
        dropped.get(reason).increment();
    }

    public void closed(CloseReason reason) {
        closed.get(reason).increment();
    }

    public void rateLimited(RateLimitBucket bucket, RateLimitOutcome outcome) {
        rateLimited.get(bucket).get(outcome).increment();
    }

    public void unwritable() {
        unwritable.increment();
    }

    public void flushed(FlushTrigger trigger) {
        flushes.get(trigger).increment();
    }

    /**
     * Called once per connection, on its event loop, where the loop's thread is known without blocking. Tags follow
     * Micrometer's Netty binder, so the series joins {@code netty.eventexecutor.tasks.pending}.
     */
    public Counter handoffs(EventExecutor executor) {
        return handoffs.computeIfAbsent(
                executor,
                e -> Counter.builder("l2nx.network.outbound.handoffs")
                        .description("Tasks with outbound frames handed to an event loop")
                        .tag("group", "io")
                        .tag("name", threadName(e))
                        .register(registry));
    }

    /** Called once per event loop and sending loop, on the sending loop. */
    public void backlog(EventExecutor executor, AtomicLong bytes) {
        Gauge.builder("l2nx.network.outbound.backlog", bytes, AtomicLong::get)
                .description("Outbound bytes a loop has handed to an event loop that has not spread them yet")
                .baseUnit(BaseUnits.BYTES)
                .tag("group", "io")
                .tag("name", threadName(executor))
                .register(registry);
    }

    private record Unsupported(String protocol, String type) {}

    private static String threadName(EventExecutor executor) {
        return executor instanceof SingleThreadEventExecutor single
                ? single.threadProperties().name()
                : executor.getClass().getSimpleName();
    }

    public void bindEventLoops(NetworkEventLoops loops) {
        new NettyEventExecutorMetrics(loops.boss(), Tags.of("group", "boss")).bindTo(registry);
        new NettyEventExecutorMetrics(loops.workers(), Tags.of("group", "io")).bindTo(registry);
    }

    public void bindAllocator(ByteBufAllocator allocator) {
        if (allocator instanceof ByteBufAllocatorMetricProvider provider) {
            new NettyAllocatorMetrics(provider).bindTo(registry);
        }
    }

    private record ViewEventCounters(Counter written, Counter sent) {}
}
