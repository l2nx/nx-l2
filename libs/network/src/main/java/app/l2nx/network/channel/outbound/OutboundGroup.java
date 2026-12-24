/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import io.netty.buffer.ByteBuf;
import io.netty.util.concurrent.EventExecutor;
import java.util.List;

/** Connections of one event loop that get their frames together. Its members come and go between two sends, at no more than the price of an array. */
public final class OutboundGroup {
    private final EventExecutor eventLoop;
    private final Members<OutboundBatch.Receiver> receivers;

    /** @param queues at least one, all of one event loop */
    public OutboundGroup(List<OutboundQueue> queues) {
        this(
                queues.getFirst().eventLoop(),
                queues.stream().map(OutboundQueue::receiver).toArray(OutboundBatch.Receiver[]::new));
    }

    OutboundGroup(EventExecutor eventLoop, OutboundBatch.Receiver... receivers) {
        this.eventLoop = eventLoop;
        this.receivers = new Members<>(receivers, receivers.length);
    }

    /** @param queue of the same event loop */
    public void add(OutboundQueue queue) {
        add(queue.receiver());
    }

    void add(OutboundBatch.Receiver receiver) {
        receivers.add(receiver);
    }

    /** @param index the last one takes it */
    public void remove(int index) {
        receivers.remove(index);
    }

    /**
     * Takes over the reference to the frame.
     *
     * @param handoff an open one: outside a pass there is no batch, and each queue takes the frame by itself
     */
    public void send(ByteBuf frame, OutboundHandoff handoff) {
        receivers.lentUntil(handoff.add(eventLoop, receivers.array(), receivers.size(), frame, false));
    }
}
