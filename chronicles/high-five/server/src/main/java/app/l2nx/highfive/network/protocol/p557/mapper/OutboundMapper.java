/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** Runs on the emitting thread and must be free of side effects. */
public interface OutboundMapper<E extends ViewEvent> {
    Class<E> eventType();

    /**
     * A {@code GameServerPacket} of l2-protocol, or a {@code WirePacket} while l2-protocol lacks the record: its
     * interface is sealed.
     *
     * @return a {@code List} of them for an event that takes several packets, sent in order; {@code null} when the client
     *     cannot be shown the event yet, which is counted as unsupported
     */
    Object map(E event);

    default int sizeHint() {
        return 64;
    }
}
