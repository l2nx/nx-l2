/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import app.l2nx.network.channel.outbound.OutboundHandoff;
import java.util.concurrent.Executor;

public final class NetworkHandoff {
    private final OutboundHandoff outbound = new OutboundHandoff();

    /** @param waker one thread that wakes the event loops for this loop; set before the first pass */
    public void wakeOn(Executor waker) {
        outbound.wakeOn(waker);
    }

    public void open() {
        outbound.open();
    }

    public void wake() {
        outbound.wake();
    }

    public OutboundHandoff outbound() {
        return outbound;
    }
}
