/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import lombok.Builder;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * The connections of the clients of a server.
 *
 * @param transport how the server talks to the system; {@code auto} is epoll on Linux and NIO elsewhere
 * @param workerThreads 0 takes half of the available processors, at most 8
 * @param maxFrame the largest packet a client may send
 * @param pingInterval game server, once the account is accepted: a client that is silent so long gets a ping
 * @param pingMisses game server: so many pings in a row without an answer close the connection
 * @param handshakeTimeout from the connection to the protocol version, on the login server to {@code AuthGameGuard}
 * @param authTimeout from the connection to an account that is accepted
 * @param inboundQueueLimit game server: packets of one client that may wait; with more the server reads no further
 *     until half have run
 * @param packetsPerDrain game server: packets of one client that run before it is the turn of the next
 * @param maxConcurrentDrains game server: clients whose packets run at the same time
 * @param writeBufferLow a slow client counts as recovered when less than this waits for it
 * @param writeBufferHigh a client counts as slow when more than this waits for it
 * @param outboundLimit unsent bytes that close the connection
 * @param flushInterval average time between two sends to one client in a crowd; longer saves processor time, shorter
 *     shows events sooner, and a client that gets few packets never waits
 * @param slowClientTimeout a client that stays slow so long is disconnected
 * @param connectionsPerIp open at once from one IPv4 address or one IPv6 /64
 * @param acceptPerIpPerSecond new ones in a second from one IPv4 address or one IPv6 /64
 * @param maxConnections open at once in all
 * @param shutdownQuietPeriod at a stop: silence before the network threads end
 * @param shutdownTimeout at a stop: the most that each step of the network may take
 */
@Validated
@Builder(toBuilder = true)
@ConfigurationProperties("l2nx.network")
public record NetworkProperties(
        @NotNull @DefaultValue("auto") Transport transport,
        @PositiveOrZero @DefaultValue("0") int workerThreads,
        @NotNull @DefaultValue("16KB") DataSize maxFrame,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("30s")
        Duration pingInterval,

        @Positive @DefaultValue("3") int pingMisses,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("10s")
        Duration handshakeTimeout,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("60s")
        Duration authTimeout,

        @Positive @DefaultValue("256") int inboundQueueLimit,
        @Positive @DefaultValue("16") int packetsPerDrain,
        @Positive @DefaultValue("32") int maxConcurrentDrains,
        @NotNull @Valid @DefaultValue DecodeErrorLimit decodeErrorLimit,
        @NotNull @Valid @DefaultValue RateLimits rateLimit,
        @NotNull @DefaultValue("32KB") DataSize writeBufferLow,
        @NotNull @DefaultValue("128KB") DataSize writeBufferHigh,
        @NotNull @DefaultValue("1MB") DataSize outboundLimit,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("25ms")
        Duration flushInterval,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("10s")
        Duration slowClientTimeout,

        @Positive @DefaultValue("10") int connectionsPerIp,
        @Positive @DefaultValue("5") int acceptPerIpPerSecond,
        @Positive @DefaultValue("10000") int maxConnections,
        @NotNull @DurationMin(nanos = 0) @DefaultValue("2s") Duration shutdownQuietPeriod,

        @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("15s")
        Duration shutdownTimeout) {

    /**
     * Game server: packets that cannot be read or that fail, more of which close the connection.
     *
     * @param count so many are forgiven
     * @param window within this time
     */
    @Builder(toBuilder = true)
    public record DecodeErrorLimit(
            @Positive @DefaultValue("10") int count,

            @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("60s")
            Duration window) {}

    /**
     * What one client may send. The server stops reading from who sends more, until it has caught up.
     *
     * @param pausedBeforeClose how long a connection may stand paused for its rate within a minute; longer closes it
     *     as a flood
     */
    @Builder(toBuilder = true)
    public record RateLimits(
            @NotNull @Valid @DefaultValue PacketLimit packets,
            @NotNull @Valid @DefaultValue ByteLimit bytes,

            @NotNull @DurationMin(nanos = 0, inclusive = false) @DurationMax(minutes = 1) @DefaultValue("30s")
            Duration pausedBeforeClose) {}

    /**
     * A frame costs one packet. {@code perSecond} is at most one per nanosecond, the fastest refill Bucket4j accepts.
     *
     * @param burst at once
     * @param perSecond in a second, over time
     */
    @Builder(toBuilder = true)
    public record PacketLimit(
            @Positive @DefaultValue("200") int burst,

            @Positive @Max(1_000_000_000) @DefaultValue("100")
            int perSecond) {}

    /**
     * A frame costs its length, the length header included.
     *
     * @param burst at once, at least {@code max-frame}
     * @param perSecond in a second, over time
     */
    @Builder(toBuilder = true)
    public record ByteLimit(
            @NotNull @DefaultValue("256KB") DataSize burst,
            @NotNull @DefaultValue("64KB") DataSize perSecond) {

        @AssertTrue(message = "rate-limit.bytes per-second must be positive and at most 1000000000 bytes")
        public boolean isPerSecondInRange() {
            return (perSecond == null) || ((perSecond.toBytes() > 0) && (perSecond.toBytes() <= 1_000_000_000L));
        }
    }

    @AssertTrue(message = "max-frame must be positive and at most 65535 bytes")
    public boolean isMaxFrameInRange() {
        return (maxFrame != null) && (maxFrame.toBytes() > 0) && (maxFrame.toBytes() <= 0xFFFF);
    }

    @AssertTrue(message = "write-buffer-low must be at least 0 and at most write-buffer-high, which must fit an int")
    public boolean isWatermarkValid() {
        return (writeBufferLow == null)
                || (writeBufferHigh == null)
                || ((writeBufferLow.toBytes() >= 0)
                        && (writeBufferLow.toBytes() <= writeBufferHigh.toBytes())
                        && (writeBufferHigh.toBytes() <= Integer.MAX_VALUE));
    }

    /** A smaller burst would throttle every frame of the largest size the frame decoder lets through. */
    @AssertTrue(message = "rate-limit.bytes.burst must hold at least one frame of max-frame")
    public boolean isByteBurstAtLeastMaxFrame() {
        return (maxFrame == null)
                || (rateLimit == null)
                || (rateLimit.bytes() == null)
                || (rateLimit.bytes().burst() == null)
                || (rateLimit.bytes().burst().toBytes() >= maxFrame.toBytes());
    }

    @AssertTrue(message = "shutdown-quiet-period must not exceed shutdown-timeout")
    public boolean isShutdownQuietPeriodWithinTimeout() {
        return (shutdownQuietPeriod == null)
                || (shutdownTimeout == null)
                || (shutdownQuietPeriod.compareTo(shutdownTimeout) <= 0);
    }

    public static NetworkProperties defaults() {
        return Defaults.VALUE;
    }

    /** Bound once, when first asked for. */
    private static final class Defaults {
        static final NetworkProperties VALUE =
                new Binder(new MapConfigurationPropertySource()).bindOrCreate("l2nx.network", NetworkProperties.class);
    }
}
