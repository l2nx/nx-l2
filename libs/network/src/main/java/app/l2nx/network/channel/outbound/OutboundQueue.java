/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.metrics.model.DropReason;
import app.l2nx.protocol.codec.FrameCipher;
import io.micrometer.core.instrument.Counter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundBuffer;
import io.netty.channel.ChannelPromise;
import io.netty.util.AttributeKey;
import io.netty.util.concurrent.EventExecutor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.jctools.queues.MessagePassingQueue;
import org.jctools.queues.MpscUnboundedXaddArrayQueue;

/**
 * Sole writer of its channel, because the game's rolling XOR depends on write order. Multi-producer, single-consumer:
 * only the holder of the consumer role polls, and it hands the role back before re-checking the queue so a frame
 * offered meanwhile is never left behind.
 */
public final class OutboundQueue extends ChannelDuplexHandler {
    public static final AttributeKey<OutboundQueue> KEY = AttributeKey.valueOf("l2nx.network.outbound");
    public static final int DRAIN_BATCH = 64;

    private static final int CHUNK_SIZE = 64;
    private static final int IDLE = 0;
    private static final int SUBMITTED = 1;
    private static final int ACTIVE = 2;

    private final MessagePassingQueue<ByteBuf> queue = new MpscUnboundedXaddArrayQueue<>(CHUNK_SIZE);
    private final AtomicInteger role = new AtomicInteger(IDLE);
    private final AtomicBoolean terminationWatched = new AtomicBoolean();
    // Queued or in the open buffer: what the channel does not count yet.
    private final AtomicLong unsent = new AtomicLong();
    private final OutboundBuffer buffer;
    private final NetworkMetrics metrics;
    private final long outboundLimit;
    private final long slowClientNanos;
    private final Runnable drainTask = this::drain;
    private final OutboundBatch.Receiver batched = new Batched();
    private final OutboundBatch.Receiver[] alone = {batched};
    private volatile ChannelHandlerContext ctx;
    private volatile Counter handoffs;
    private volatile boolean closing;
    // Set by close(reason): unsent frames are released, not written, even by a drain scheduled before the close.
    private volatile boolean aborted;
    private volatile ByteBuf closeAfter;
    private ScheduledFuture<?> slowClientTimer;
    // Event loop: the last frame is written.
    private boolean ended;

    public OutboundQueue(FrameCipher cipher, NetworkProperties properties, NetworkMetrics metrics) {
        this.metrics = metrics;
        buffer = new OutboundBuffer(cipher, metrics, unsent, properties.flushInterval());
        outboundLimit = properties.outboundLimit().toBytes();
        slowClientNanos = properties.slowClientTimeout().toNanos();
    }

    public static OutboundQueue of(Channel channel) {
        return channel.attr(KEY).get();
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        handoffs = metrics.handoffs(ctx.executor());
        buffer.bind(ctx);
        this.ctx = ctx;
        ctx.channel().attr(KEY).set(this);
        // Not channelInactive: a client channel that never connects closes without becoming inactive.
        ctx.channel().closeFuture().addListener(future -> onClosed());
    }

    private void onClosed() {
        closing = true;
        buffer.release();
        // A pending drain releases the rest itself: it sees the channel closed.
        if (role.compareAndSet(IDLE, ACTIVE)) {
            discardQueued();
        }
    }

    public void send(ByteBuf frame) {
        send(frame, null);
    }

    /**
     * @param handoff the sender's hand-off: while open the frame goes with its batch; {@code null} or closed, the event
     *     loop is woken at once
     */
    public void send(ByteBuf frame, OutboundHandoff handoff) {
        if (closing) {
            frame.release();
            metrics.dropped(DropReason.CLOSED);
            return;
        }
        if ((handoff != null) && handoff.isOpen()) {
            handoff.add(ctx.executor(), alone, 1, frame, false);
        } else {
            enqueue(frame);
        }
    }

    public ChannelFuture sendAndClose(ByteBuf frame) {
        return sendAndClose(frame, null);
    }

    /** @param handoff as in {@link #send(ByteBuf, OutboundHandoff)}: the last frame must not overtake the batch */
    public ChannelFuture sendAndClose(ByteBuf frame, OutboundHandoff handoff) {
        final Channel channel = ctx.channel();
        if (closing) {
            frame.release();
            metrics.dropped(DropReason.CLOSED);
            return channel.closeFuture();
        }
        closing = true;
        if ((handoff != null) && handoff.isOpen()) {
            handoff.add(ctx.executor(), alone, 1, frame, true);
        } else {
            closeAfter = frame;
            enqueue(frame);
        }
        return channel.closeFuture();
    }

    /** Closes behind what was sent, without a frame of its own; a direct close would overtake the open hand-off. */
    public void closeBehind(OutboundHandoff handoff) {
        sendAndClose(Unpooled.EMPTY_BUFFER, handoff);
    }

    public void close(CloseReason reason) {
        aborted = true;
        closing = true;
        Connections.close(ctx.channel(), reason);
    }

    public boolean isClosing() {
        return closing;
    }

    EventExecutor eventLoop() {
        return ctx.executor();
    }

    public OutboundLane lane() {
        return new OutboundLane(ctx.executor());
    }

    OutboundBatch.Receiver receiver() {
        return batched;
    }

    public long pendingBytes() {
        return unsent.get() + channelPending(ctx.channel());
    }

    // Never writes inline, even on the event loop: encoding the key packet switches inbound decryption on, and clear
    // frames decoded later in the same channelRead must still pass in clear.
    private void enqueue(ByteBuf frame) {
        final long pending = unsent.addAndGet(frame.readableBytes()) + channelPending(ctx.channel());
        queue.offer(frame);
        if (pending > outboundLimit) {
            close(CloseReason.OUTBOUND_LIMIT);
        }
        submit();
    }

    private void checkLimit() {
        if (pendingBytes() > outboundLimit) {
            close(CloseReason.OUTBOUND_LIMIT);
        }
    }

    private void writeLast() {
        ended = true;
        final ChannelFuture written = buffer.writeLast().addListener(ChannelFutureListener.CLOSE);
        if (written.isDone()) {
            return;
        }
        // A client that stopped reading never takes it, and with little pending the channel stays writable, so the
        // slow client timer below does not run.
        final Channel channel = ctx.channel();
        final ScheduledFuture<?> deadline =
                ctx.executor().schedule(() -> close(CloseReason.SLOW), slowClientNanos, TimeUnit.NANOSECONDS);
        channel.closeFuture().addListener(_ -> deadline.cancel(false));
    }

    // The outbound buffer keeps its total in a volatile field, so any producer thread reads the live value.
    private static long channelPending(Channel channel) {
        final ChannelOutboundBuffer buffer = channel.unsafe().outboundBuffer();
        return buffer == null ? 0 : buffer.totalPendingWriteBytes();
    }

    private void submit() {
        if (!role.compareAndSet(IDLE, SUBMITTED)) {
            return;
        }
        final EventExecutor executor = ctx.executor();
        try {
            executor.execute(drainTask);
        } catch (RejectedExecutionException e) {
            // The event loop will never drain. Only a termination listener can have taken the role meanwhile.
            if (role.compareAndSet(SUBMITTED, ACTIVE)) {
                discardQueued();
            }
            return;
        }
        handoffs.increment();
        if (executor.isShutdown() && terminationWatched.compareAndSet(false, true)) {
            // A task accepted while the loop terminates may be dropped unrun; the termination future completes after
            // that, so one listener reclaims whatever was dropped.
            executor.terminationFuture().addListener(future -> reclaimAfterTermination());
        }
    }

    private void reclaimAfterTermination() {
        if (role.compareAndSet(SUBMITTED, ACTIVE) || role.compareAndSet(IDLE, ACTIVE)) {
            discardQueued();
        }
    }

    /** Only for the holder of the role: releases what is queued and hands the role back. */
    private void discardQueued() {
        do {
            releaseQueued();
            role.set(IDLE);
        } while (!queue.isEmpty() && role.compareAndSet(IDLE, ACTIVE));
    }

    private void drain() {
        if (!role.compareAndSet(SUBMITTED, ACTIVE)) {
            return;
        }
        final Channel channel = ctx.channel();
        if (!aborted && channel.isOpen() && !channel.isActive()) {
            // Still connecting: the frames wait for channelActive, which runs on this loop after this drain.
            role.set(IDLE);
            return;
        }
        int taken = 0;
        ByteBuf frame;
        while ((taken < DRAIN_BATCH) && ((frame = queue.poll()) != null)) {
            if (aborted || !channel.isOpen()) {
                drop(frame);
                continue;
            }
            // Before the append: it releases the frame, and a sender may get the same pooled object for the last one.
            final boolean last = frame == closeAfter;
            append(frame);
            frame.release();
            if (last) {
                writeLast();
                discardQueued();
                return;
            }
            taken++;
        }

        buffer.flush();
        checkLimit();
        role.set(IDLE);
        if (!queue.isEmpty()) {
            submit();
        }
    }

    /** Returns whether the buffer was full and has left. */
    private boolean append(ByteBuf frame) {
        if (!frame.isReadable()) {
            return false;
        }
        try {
            return buffer.append(frame);
            // An Error too (no direct memory left): escaping the drain it would keep the consumer role for good.
        } catch (RuntimeException | Error e) {
            ctx.pipeline().fireExceptionCaught(e);
            return false;
        }
    }

    private void releaseQueued() {
        ByteBuf frame;
        while ((frame = queue.poll()) != null) {
            drop(frame);
        }
    }

    private void drop(ByteBuf frame) {
        unsent.addAndGet(-frame.readableBytes());
        frame.release();
        metrics.dropped(DropReason.CLOSED);
    }

    /** An ordinary close still sends the drained frames that wait in the open buffer for their flush slot. */
    @Override
    public void close(ChannelHandlerContext ctx, ChannelPromise promise) {
        if (!aborted) {
            buffer.flushNow();
        }
        ctx.close(promise);
    }

    @Override
    public void channelWritabilityChanged(ChannelHandlerContext ctx) {
        if (!ctx.channel().isWritable()) {
            metrics.unwritable();
            if (slowClientTimer == null) {
                slowClientTimer = ctx.executor()
                        .schedule(
                                () -> {
                                    slowClientTimer = null;
                                    if (!ctx.channel().isWritable()) {
                                        close(CloseReason.SLOW);
                                    }
                                },
                                slowClientNanos,
                                TimeUnit.NANOSECONDS);
            }
        } else if (slowClientTimer != null) {
            slowClientTimer.cancel(false);
            slowClientTimer = null;
        }
        ctx.fireChannelWritabilityChanged();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        closing = true;
        if (slowClientTimer != null) {
            slowClientTimer.cancel(false);
            slowClientTimer = null;
        }
        ctx.fireChannelInactive();
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        if (!queue.isEmpty()) {
            submit();
        }
        ctx.fireChannelActive();
    }

    private final class Batched implements OutboundBatch.Receiver {
        // Whether the batch that runs has a frame of this connection in the buffer.
        private boolean received;

        @Override
        public boolean receive(ByteBuf frame, boolean last) {
            // Not closing: that is set with the last frame, and these were sent before it.
            if (aborted || ended || !ctx.channel().isOpen()) {
                metrics.dropped(DropReason.CLOSED);
                return false;
            }
            unsent.addAndGet(frame.readableBytes());
            if (append(frame)) {
                checkLimit();
            }
            if (last) {
                writeLast();
            }
            final boolean first = !received;
            received = true;
            return first;
        }

        @Override
        public void flushReceived() {
            received = false;
            if (!ended) {
                buffer.flush();
                checkLimit();
            }
        }

        @Override
        public void frameLost(CloseReason reason) {
            metrics.dropped(DropReason.CLOSED);
            if (!aborted) {
                close(reason);
            }
        }

        @Override
        public Counter watch(AtomicLong backlog) {
            metrics.backlog(ctx.executor(), backlog);
            return handoffs;
        }
    }
}
