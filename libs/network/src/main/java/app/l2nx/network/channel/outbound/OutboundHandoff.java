/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.outbound.OutboundBatch.Receiver;
import io.micrometer.core.instrument.Counter;
import io.netty.buffer.ByteBuf;
import io.netty.util.concurrent.EventExecutor;
import io.netty.util.concurrent.MultithreadEventExecutorGroup;
import io.netty.util.internal.PlatformDependent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jctools.queues.atomic.SpscUnboundedAtomicArrayQueue;

/**
 * Collects what a loop sends while open, one {@link OutboundBatch} per event loop, and hands every batch over when it
 * closes. Confined to the opening thread, but for {@link #wakeEventLoops}.
 */
@Slf4j
public final class OutboundHandoff {
    /** Of the direct memory: what event loops that fall behind may hold in frames, all of them together. */
    private static final int BACKLOG_SHARE = 4;

    private static final int FIRST_CAPACITY = 64;
    private static final int CHUNK_SIZE = 16;
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    // In the order the event loops were first used, so a run does not depend on identity hashes.
    private final Map<EventExecutor, Lane> lanes = new LinkedHashMap<>();
    private final long backlogLimit;
    // The same lanes for the thread that wakes.
    private volatile List<Lane> known = List.of();
    private Executor waker = Runnable::run;
    private boolean open;
    private long sentBytes;

    public OutboundHandoff() {
        this(PlatformDependent.maxDirectMemory() / BACKLOG_SHARE);
    }

    /** @param backlogLimit bytes for all event loops of a group together */
    OutboundHandoff(long backlogLimit) {
        this.backlogLimit = backlogLimit;
    }

    /**
     * Waking an event loop is a system call, so the sender leaves all but one of them to another thread.
     *
     * @param waker one thread; set before the first pass, without it the sender wakes them itself
     */
    public void wakeOn(Executor waker) {
        this.waker = waker;
    }

    public void open() {
        open = true;
    }

    public boolean isOpen() {
        return open;
    }

    /**
     * Takes over the reference to the frame.
     *
     * @return tells when the array of the receivers may change
     */
    OutboundBatch.Reading add(EventExecutor executor, Receiver[] receivers, int count, ByteBuf frame, boolean last) {
        Lane lane = lanes.get(executor);
        if (lane == null) {
            final AtomicLong backlog = new AtomicLong();
            lane = new Lane(executor, limitOf(executor), backlog, receivers[0].watch(backlog));
            lanes.put(executor, lane);
            known = List.copyOf(lanes.values());
        }
        if (lane.batch == null) {
            lane.batch = new OutboundBatch(lane.capacity, lane.backlog);
        }
        lane.batch.add(receivers, count, frame, last);
        sentBytes += (long) frame.readableBytes() * count;
        return lane.batch.reading();
    }

    /** All so far, a shared frame once for each of its receivers. */
    public long sentBytes() {
        return sentBytes;
    }

    private long limitOf(EventExecutor executor) {
        return executor.parent() instanceof MultithreadEventExecutorGroup group
                ? backlogLimit / group.executorCount()
                : backlogLimit;
    }

    /** Hands every batch over and has their event loops woken, each once. */
    public void wake() {
        open = false;
        boolean handedOver = false;
        for (Lane lane : lanes.values()) {
            if (lane.batch != null) {
                handedOver |= lane.handOver();
            }
        }
        if (handedOver) {
            waker.execute(this::wakeEventLoops);
        }
    }

    private void wakeEventLoops() {
        for (Lane lane : known) {
            lane.wake();
        }
    }

    /**
     * The batches of one event loop. The sender puts them in before anybody is woken and the event loop takes out all it
     * finds, so their order does not depend on the wake-ups.
     */
    @RequiredArgsConstructor
    private static final class Lane implements Runnable {
        private final EventExecutor executor;
        private final long limit;
        private final AtomicLong backlog;
        private final Counter handoffs;
        private final Queue<OutboundBatch> batches = new SpscUnboundedAtomicArrayQueue<>(CHUNK_SIZE);
        // A wake-up is on its way: the event loop will find whatever is put in until it starts.
        private final AtomicBoolean woken = new AtomicBoolean();
        private int capacity = FIRST_CAPACITY;
        private OutboundBatch batch;

        /** Returns whether there is something to wake the event loop for. */
        private boolean handOver() {
            final OutboundBatch full = batch;
            batch = null;
            // The next pass is likely to send about as much.
            capacity = Math.max(FIRST_CAPACITY, full.size());
            final long behind = backlog.getAndAdd(full.bytes());
            // An event loop with nothing to do takes a batch of any size: a mass login is no reason to close anybody.
            if ((behind > 0) && ((behind + full.bytes()) > limit)) {
                if (RATE.tryAcquire("overrun")) {
                    log.warn(
                            "Event loop {} is {} bytes behind: closing the connections of its batch", executor, behind);
                }
                full.overrun();
                return false;
            }
            if ((behind > (limit / 2)) && RATE.tryAcquire("behind")) {
                log.warn("Event loop {} is {} bytes behind, over half of its limit", executor, behind);
            }
            batches.add(full);
            return true;
        }

        private void wake() {
            if (batches.isEmpty() || woken.getAndSet(true)) {
                return;
            }
            try {
                executor.execute(this);
                handoffs.increment();
            } catch (RejectedExecutionException e) {
                log.debug("Event loop {} rejected a batch while shutting down", executor);
                woken.set(false);
            } catch (RuntimeException | Error e) {
                // The others are woken all the same, and this one again after the next pass.
                log.error("Waking event loop {} failed", executor, e);
                woken.set(false);
            }
            if (executor.isShuttingDown()) {
                // Rejected or dropped unrun, nobody takes these batches; the event loop itself is done by then.
                executor.terminationFuture().addListener(_ -> discard());
            }
        }

        /** On the event loop. */
        @Override
        public void run() {
            // Before the first look: a batch put in later comes with a wake-up of its own.
            woken.getAndSet(false);
            OutboundBatch next;
            while ((next = batches.poll()) != null) {
                next.run();
            }
        }

        private void discard() {
            woken.getAndSet(false);
            OutboundBatch next;
            while ((next = batches.poll()) != null) {
                next.discard();
            }
        }
    }
}
