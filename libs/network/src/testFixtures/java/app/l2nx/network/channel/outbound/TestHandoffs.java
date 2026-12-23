/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.channel.CloseReason;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.EventExecutor;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Sends an empty frame through a hand-off, for tests that may not load {@link OutboundQueue}: its jctools queue reaches for
 * {@code sun.misc.Unsafe}, which the engine's tests deny.
 */
public final class TestHandoffs {
    private TestHandoffs() {}

    public static void defer(OutboundHandoff handoff, EventExecutor executor) {
        handoff.add(executor, new OutboundBatch.Receiver[] {new Ignoring()}, 1, Unpooled.EMPTY_BUFFER, false);
    }

    private static final class Ignoring implements OutboundBatch.Receiver {
        @Override
        public boolean receive(ByteBuf frame, boolean last) {
            return false;
        }

        @Override
        public void flushReceived() {}

        @Override
        public void frameLost(CloseReason reason) {}

        @Override
        public Counter watch(AtomicLong backlog) {
            return new SimpleMeterRegistry().counter("handoffs");
        }
    }
}
