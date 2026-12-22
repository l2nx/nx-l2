/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.network.metrics.model.FlushTrigger;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.concurrent.Ticker;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Frames of one connection sealed back to back and handed to the channel as a single write. Confined to the event loop.
 * Holds memory only between the first frame after a flush and the next flush.
 */
final class OutboundBuffer {
    static final int MIN_CAPACITY = 256;
    /** At this size the bytes already pay for the system call, so the flush rate is ignored. */
    static final int FULL = 32 * 1024;

    static final int FLUSH_BURST = 4;

    private final FrameCipher cipher;
    private final NetworkMetrics metrics;
    private final AtomicLong unsent;
    private final long flushInterval;
    private ChannelHandlerContext ctx;
    private Ticker ticker;
    private ByteBuf open;
    // A slow client keeps its buffers until the socket takes them, so each is as large as the last flush needed.
    private int capacity = MIN_CAPACITY;
    // Sender-counted bytes (no padding) of the frames appended since the last take, failed seals included.
    private int counted;
    // Generic cell rate algorithm: when the connection will have paid for every flush it made.
    private long paidAt;
    private boolean waitsForSlot;

    OutboundBuffer(FrameCipher cipher, NetworkMetrics metrics, AtomicLong unsent, Duration flushInterval) {
        this.cipher = cipher;
        this.metrics = metrics;
        this.unsent = unsent;
        this.flushInterval = flushInterval.toNanos();
    }

    void bind(ChannelHandlerContext ctx) {
        this.ctx = ctx;
        ticker = ctx.executor().ticker();
        paidAt = ticker.nanoTime();
    }

    /**
     * Only reads the frame, by absolute index: the caller keeps its reference, and event loops may append one shared
     * frame concurrently.
     *
     * @return whether the buffer was full and has left
     * @throws IllegalArgumentException when the frame has no header room or outgrows the length field; the buffered
     *     frames stay intact
     */
    boolean append(ByteBuf frame) {
        assert ctx.executor().inEventLoop();
        if (open == null) {
            open = ctx.alloc().buffer(capacity);
        }
        final int size = frame.readableBytes();
        final int start = open.writerIndex();
        counted += size;
        open.writeBytes(frame, frame.readerIndex(), size);
        open.readerIndex(start);
        try {
            Frames.seal(open, cipher);
            open.readerIndex(0);
        } catch (RuntimeException | Error e) {
            open.setIndex(0, start);
            throw e;
        }
        if (open.readableBytes() < FULL) {
            return false;
        }
        write(ticker.nanoTime(), FlushTrigger.FULL);
        return true;
    }

    void flush() {
        if ((open == null) || waitsForSlot) {
            return;
        }
        final long now = ticker.nanoTime();
        final long wait = paidAt - ((FLUSH_BURST - 1) * flushInterval) - now;
        if (wait <= 0) {
            write(now, FlushTrigger.PACED);
        } else {
            waitsForSlot = true;
            ctx.executor().schedule(this::slotReached, wait, TimeUnit.NANOSECONDS);
        }
    }

    private void slotReached() {
        waitsForSlot = false;
        flush();
    }

    void flushNow() {
        if (open != null) {
            write(ticker.nanoTime(), FlushTrigger.IMMEDIATE);
        }
    }

    ChannelFuture writeLast() {
        // The last frame may have filled the buffer, which has left then: an empty write completes behind it.
        return ctx.writeAndFlush(open == null ? Unpooled.EMPTY_BUFFER : take(FlushTrigger.IMMEDIATE));
    }

    private void write(long now, FlushTrigger trigger) {
        // Full and immediate flushes may overdraw the rate; capping the debt keeps any later wait within one interval.
        final long debt = Math.max(0, paidAt - now) + flushInterval;
        paidAt = now + Math.min(debt, FLUSH_BURST * flushInterval);
        ctx.writeAndFlush(take(trigger), ctx.voidPromise());
    }

    private ByteBuf take(FlushTrigger trigger) {
        final ByteBuf taken = open;
        open = null;
        capacity = Math.clamp(2L * Integer.highestOneBit(taken.readableBytes()), MIN_CAPACITY, FULL);
        unsent.addAndGet(-counted);
        counted = 0;
        metrics.bytes(Direction.OUT, taken.readableBytes());
        metrics.flushed(trigger);
        return taken;
    }

    void release() {
        if (open != null) {
            open.release();
            open = null;
            unsent.addAndGet(-counted);
            counted = 0;
        }
    }
}
