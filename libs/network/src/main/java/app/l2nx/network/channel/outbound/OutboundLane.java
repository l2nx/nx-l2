/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import io.netty.util.concurrent.EventExecutor;

/** The event loop of a connection for those who only compare it: equal for connections that can form a group. */
public final class OutboundLane {
    private final EventExecutor eventLoop;

    OutboundLane(EventExecutor eventLoop) {
        this.eventLoop = eventLoop;
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof OutboundLane lane) && (lane.eventLoop == eventLoop);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(eventLoop);
    }
}
