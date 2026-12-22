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
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Collects what a loop sends while open, one {@link OutboundBatch} per event loop, and hands every batch over as one task
 * when it closes. Confined to the opening thread.
 */
@Slf4j
public final class OutboundHandoff {
    /** Of the direct memory: what event loops that fall behind may hold in frames, all of them together. */
    private static final int BACKLOG_SHARE = 4;

    private static final int FIRST_CAPACITY = 64;
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    // In the order the event loops were first used, so a run does not depend on identity hashes.
    private final Map<EventExecutor, Lane> lanes = new LinkedHashMap<>();
    private final long backlogLimit;
    private boolean open;

    public OutboundHandoff() {
        this(PlatformDependent.maxDirectMemory() / BACKLOG_SHARE);
    }

    /** @param backlogLimit bytes for all event loops of a group together */
    OutboundHandoff(long backlogLimit) {
        this.backlogLimit = backlogLimit;
    }

    @RequiredArgsConstructor
    private static final class Lane {
        private final EventExecutor executor;
        private final long limit;
        private final AtomicLong backlog;
        private final Counter handoffs;
        private int capacity = FIRST_CAPACITY;
        private OutboundBatch batch;
    }

    public void open() {
        open = true;
    }

    public boolean isOpen() {
        return open;
    }

    /** Takes over the reference to the frame. */
    void add(EventExecutor executor, Receiver[] receivers, ByteBuf frame, boolean last) {
        Lane lane = lanes.get(executor);
        if (lane == null) {
            final AtomicLong backlog = new AtomicLong();
            lane = new Lane(executor, limitOf(executor), backlog, receivers[0].watch(backlog));
            lanes.put(executor, lane);
        }
        if (lane.batch == null) {
            lane.batch = new OutboundBatch(lane.capacity, lane.backlog);
        }
        lane.batch.add(receivers, frame, last);
    }

    private long limitOf(EventExecutor executor) {
        return executor.parent() instanceof MultithreadEventExecutorGroup group
                ? backlogLimit / group.executorCount()
                : backlogLimit;
    }

    /** Hands every batch over, wakes each event loop once; a failure is rethrown after the others are done. */
    public void wake() {
        open = false;
        Throwable failure = null;
        for (Lane lane : lanes.values()) {
            if (lane.batch == null) {
                continue;
            }
            final OutboundBatch batch = lane.batch;
            lane.batch = null;
            // The next pass is likely to send about as much.
            lane.capacity = Math.max(FIRST_CAPACITY, batch.size());
            try {
                handOver(lane, batch);
            } catch (Throwable e) {
                if (failure == null) {
                    failure = e;
                } else {
                    failure.addSuppressed(e);
                }
            }
        }
        switch (failure) {
            case null -> {}
            case Error error -> throw error;
            case RuntimeException exception -> throw exception;
            default -> throw new IllegalStateException("Outbound hand-off failed", failure);
        }
    }

    private static void handOver(Lane lane, OutboundBatch batch) {
        final long behind = lane.backlog.getAndAdd(batch.bytes());
        final long backlog = behind + batch.bytes();
        // An event loop with nothing to do takes a batch of any size: a mass login is no reason to close anybody.
        if ((behind > 0) && (backlog > lane.limit)) {
            if (RATE.tryAcquire("overrun")) {
                log.warn(
                        "Event loop {} is {} bytes behind: closing the connections of its batch",
                        lane.executor,
                        behind);
            }
            batch.overrun();
            return;
        }
        if ((behind > (lane.limit / 2)) && RATE.tryAcquire("behind")) {
            log.warn("Event loop {} is {} bytes behind, over half of its limit", lane.executor, behind);
        }
        try {
            lane.executor.execute(batch);
        } catch (RejectedExecutionException e) {
            log.debug("Event loop {} rejected a batch while shutting down", lane.executor);
            batch.discard();
            return;
        }
        lane.handoffs.increment();
        if (lane.executor.isShuttingDown()) {
            // A task accepted while the loop terminates may be dropped unrun; the termination future completes after
            // that.
            lane.executor.terminationFuture().addListener(_ -> batch.discardIfNotRun());
        }
    }
}
