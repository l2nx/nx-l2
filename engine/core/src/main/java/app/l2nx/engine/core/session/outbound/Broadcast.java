/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

/** One event on its way to many clients, with the frames each protocol has written for it. */
public final class Broadcast implements AutoCloseable {
    private final ViewEvent event;
    // A few at most, one for each protocol and language.
    private final List<Written> written = new ArrayList<>(2);

    Broadcast(ViewEvent event) {
        this.event = event;
    }

    public ViewEvent event() {
        return event;
    }

    /**
     * @param variant tells apart the viewers of one protocol who get different frames, by its language for example
     * @return {@code null} until some are kept
     */
    public List<ByteBuf> frames(Object protocol, Object variant) {
        // By index: an iterator per receiver would be garbage.
        for (int i = 0; i < written.size(); i++) {
            final Written kept = written.get(i);
            if ((kept.protocol() == protocol) && kept.variant().equals(variant)) {
                return kept.frames();
            }
        }
        return null;
    }

    /** Takes ownership. An empty list is not kept: the next client may get frames. */
    public void keep(Object protocol, Object variant, List<ByteBuf> frames) {
        if (!frames.isEmpty()) {
            written.add(new Written(protocol, variant, frames));
        }
    }

    @Override
    public void close() {
        written.forEach(kept -> kept.frames().forEach(ByteBuf::release));
    }

    private record Written(Object protocol, Object variant, List<ByteBuf> frames) {}
}
