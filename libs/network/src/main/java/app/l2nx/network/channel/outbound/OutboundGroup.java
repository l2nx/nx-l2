/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import io.netty.buffer.ByteBuf;
import io.netty.util.concurrent.EventExecutor;
import java.util.List;

/** Connections of one event loop that get a frame as one entry of the hand-off. Immutable, since a batch keeps it. */
public final class OutboundGroup {
    private final EventExecutor eventLoop;
    private final OutboundBatch.Receiver[] receivers;

    /** @param queues at least one, all of one event loop */
    public OutboundGroup(List<OutboundQueue> queues) {
        eventLoop = queues.getFirst().eventLoop();
        receivers = queues.stream().map(OutboundQueue::receiver).toArray(OutboundBatch.Receiver[]::new);
    }

    /**
     * Takes over the reference to the frame.
     *
     * @param handoff an open one: outside a pass there is no batch, and each queue takes the frame by itself
     */
    public void send(ByteBuf frame, OutboundHandoff handoff) {
        handoff.add(eventLoop, receivers, frame, false);
    }
}
