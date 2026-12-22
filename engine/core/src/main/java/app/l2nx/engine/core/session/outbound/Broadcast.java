/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import io.netty.buffer.ByteBuf;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** One event on its way to many clients, with the frames each protocol has written for it. */
public final class Broadcast implements AutoCloseable {
    private final ViewEvent event;
    private final Map<Object, List<ByteBuf>> frames = new IdentityHashMap<>(2);

    Broadcast(ViewEvent event) {
        this.event = event;
    }

    public ViewEvent event() {
        return event;
    }

    /** {@code null} until the protocol has kept some. */
    public List<ByteBuf> frames(Object protocol) {
        return frames.get(protocol);
    }

    /** Takes ownership. An empty list is not kept: the next client may get frames. */
    public void keep(Object protocol, List<ByteBuf> written) {
        if (!written.isEmpty()) {
            frames.put(protocol, written);
        }
    }

    @Override
    public void close() {
        frames.values().forEach(written -> written.forEach(ByteBuf::release));
    }
}
