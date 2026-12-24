/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import io.netty.buffer.ByteBuf;
import io.netty.util.concurrent.EventExecutor;
import java.util.Arrays;
import java.util.List;

/** Connections of one event loop that get their frames together. Its members come and go between two sends, at no more than the price of an array. */
public final class OutboundGroup {
    private final EventExecutor eventLoop;
    public static final int FORM = Integer.parseInt(System.getenv().getOrDefault("FORM", "0"));
    private OutboundBatch.Receiver[] receivers;
    private int size;
    // A batch still reads the array on the event loop, so only what lies behind its members may change.
    private boolean handedOver;

    /** @param queues at least one, all of one event loop */
    public OutboundGroup(List<OutboundQueue> queues) {
        eventLoop = queues.getFirst().eventLoop();
        receivers = new OutboundBatch.Receiver[queues.size()];
        while (size < receivers.length) {
            receivers[size] = queues.get(size).receiver();
            size++;
        }
    }

    /** By a quarter: in a crowd of n there are n of each group, and half empty they would be a third of its memory. */
    public static int grown(int size) {
        return size + size / 4 + 1;
    }

    /** @param queue of the same event loop */
    public void add(OutboundQueue queue) {
        if (size == receivers.length) {
            receivers = Arrays.copyOf(receivers, grown(size));
            handedOver = false;
        }
        receivers[size++] = queue.receiver();
    }

    /** @param index in the order the members were added; those behind it move up */
    public void remove(int index) {
        if (handedOver) {
            receivers = receivers.clone();
            handedOver = false;
        }
        if (FORM == 0) {
            System.arraycopy(receivers, index + 1, receivers, index, size - index - 1);
        } else {
            receivers[index] = receivers[size - 1];
        }
        receivers[--size] = null;
    }

    /**
     * Takes over the reference to the frame.
     *
     * @param handoff an open one: outside a pass there is no batch, and each queue takes the frame by itself
     */
    public void send(ByteBuf frame, OutboundHandoff handoff) {
        handedOver = true;
        handoff.add(eventLoop, receivers, size, frame, false);
    }
}
