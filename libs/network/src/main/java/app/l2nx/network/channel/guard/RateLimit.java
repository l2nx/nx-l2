/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.model.RateLimitBucket;
import app.l2nx.network.metrics.model.RateLimitOutcome;
import app.l2nx.protocol.codec.Frames;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.local.SynchronizationStrategy;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.AttributeKey;
import io.netty.util.concurrent.Ticker;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Charges every frame before any handler can drop it. A frame over a bucket stops reading until the debt is paid
 * (TCP holds the client back, nothing is dropped); too many throttles in a minute, or a debt over a minute, close it.
 */
@Slf4j
public final class RateLimit extends ChannelInboundHandlerAdapter {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration THROTTLE_WINDOW = Duration.ofMinutes(1);
    private static final AttributeKey<Boolean> READING_STOPPED = AttributeKey.valueOf("l2nx.network.readingStopped");

    private final NetworkProperties.RateLimits limits;
    private ChannelHandlerContext ctx;
    private Ticker ticker;
    private Bucket packets;
    private Bucket bytes;
    private Bucket throttles;
    private boolean throttled;
    private long resumeAt;
    private ScheduledFuture<?> resumption;

    public RateLimit(NetworkProperties.RateLimits limits) {
        this.limits = limits;
    }

    /**
     * Event loop only: charges a packet the protocol prices above the one frame already paid.
     *
     * @return {@code false} when the charge closed the connection as a flood
     */
    public static boolean charge(Channel channel, int extraPackets) {
        return channel.pipeline().get(RateLimit.class).pay(extraPackets, 0);
    }

    /** Any thread: stops reading for good, so a throttle that ends later does not resume it. */
    public static void stopReading(Channel channel) {
        EventLoopTasks.run(channel.eventLoop(), () -> {
            channel.attr(READING_STOPPED).set(Boolean.TRUE);
            channel.config().setAutoRead(false);
        });
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        this.ctx = ctx;
        ticker = ctx.executor().ticker();
        final TimeMeter time = new TickerTime(ticker);
        packets = bucket(limits.packets().burst(), limits.packets().perSecond(), SECOND, time);
        bytes = bucket(
                limits.bytes().burst().toBytes(), limits.bytes().perSecond().toBytes(), SECOND, time);
        throttles = bucket(limits.throttlesBeforeClose(), limits.throttlesBeforeClose(), THROTTLE_WINDOW, time);
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        if (resumption != null) {
            resumption.cancel(false);
        }
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if ((msg instanceof ByteBuf frame) && !pay(1, Frames.HEADER + frame.readableBytes())) {
            frame.release();
            return;
        }
        ctx.fireChannelRead(msg);
    }

    /** {@code false} once the connection is closed: a frame read behind the close is not passed on. */
    private boolean pay(int packetCost, int byteCost) {
        final Channel channel = ctx.channel();
        if (!channel.isOpen()) {
            return false;
        }
        final long packetWait = packets.consumeIgnoringRateLimits(packetCost);
        final long byteWait = byteCost > 0 ? bytes.consumeIgnoringRateLimits(byteCost) : 0;
        final long wait = Math.max(packetWait, byteWait);
        if (wait == 0) {
            return true;
        }
        final long now = ticker.nanoTime();
        resumeAt = Math.max(resumeAt, now + wait);
        final RateLimitBucket bucket = packetWait > 0 ? RateLimitBucket.PACKETS : RateLimitBucket.BYTES;
        // One read of tiny frames can owe minutes: paused that long, the connection would outlive any idle check.
        if ((resumeAt - now) > THROTTLE_WINDOW.toNanos()) {
            return flood(channel, bucket);
        }
        if (throttled) {
            return true;
        }

        if (!throttles.tryConsume(1)) {
            return flood(channel, bucket);
        }
        Connections.metrics(channel).rateLimited(bucket, RateLimitOutcome.THROTTLED);
        throttled = true;
        channel.config().setAutoRead(false);
        resumption = ctx.executor().schedule(this::resume, wait, TimeUnit.NANOSECONDS);
        return true;
    }

    private static boolean flood(Channel channel, RateLimitBucket bucket) {
        if (RATE.tryAcquire("flood")) {
            log.warn("Connection {} closed as a flood: it kept the {} limit exceeded", channel.remoteAddress(), bucket);
        }
        Connections.metrics(channel).rateLimited(bucket, RateLimitOutcome.CLOSED);
        Connections.close(channel, CloseReason.FLOOD);
        return false;
    }

    private void resume() {
        final Channel channel = ctx.channel();
        if (!channel.isOpen()) {
            return;
        }
        final long wait = resumeAt - ticker.nanoTime();
        if (wait > 0) {
            resumption = ctx.executor().schedule(this::resume, wait, TimeUnit.NANOSECONDS);
            return;
        }
        throttled = false;
        if (channel.attr(READING_STOPPED).get() == null) {
            channel.config().setAutoRead(true);
        }
    }

    static Bucket bucket(long capacity, long refill, Duration period, TimeMeter time) {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(refill, period))
                .withCustomTimePrecision(time)
                .withSynchronizationStrategy(SynchronizationStrategy.NONE)
                .build();
    }
}
