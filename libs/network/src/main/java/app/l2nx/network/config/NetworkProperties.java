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
 * @param workerThreads 0 takes half of the available processors, at most 8
 * @param flushInterval average time between two flushes of one connection under load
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

    @Builder(toBuilder = true)
    public record DecodeErrorLimit(
            @Positive @DefaultValue("10") int count,

            @NotNull @DurationMin(nanos = 0, inclusive = false) @DefaultValue("60s")
            Duration window) {}

    /**
     * @param pausedBeforeClose how long a connection may stand paused for its rate within a minute; longer closes it as a
     *     flood
     */
    @Builder(toBuilder = true)
    public record RateLimits(
            @NotNull @Valid @DefaultValue PacketLimit packets,
            @NotNull @Valid @DefaultValue ByteLimit bytes,

            @NotNull @DurationMin(nanos = 0, inclusive = false) @DurationMax(minutes = 1) @DefaultValue("30s")
            Duration pausedBeforeClose) {}

    /** A frame costs one packet. {@code perSecond} is at most one per nanosecond, the fastest refill Bucket4j accepts. */
    @Builder(toBuilder = true)
    public record PacketLimit(
            @Positive @DefaultValue("200") int burst,

            @Positive @Max(1_000_000_000) @DefaultValue("100")
            int perSecond) {}

    /** A frame costs its length, the length header included. */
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
