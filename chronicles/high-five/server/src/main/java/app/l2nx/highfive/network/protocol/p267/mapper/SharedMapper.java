/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;

/** Does not see the viewer, so an event for many is mapped and serialized once. */
public interface SharedMapper<E extends ViewEvent> extends OutboundMapper<E> {
    /** Never a {@code ServerPacket} that depends on its receiver. */
    Object map(E event);

    @Override
    default boolean sharesFrames() {
        return true;
    }

    @Override
    default Object map(E event, GameClient viewer) {
        return map(event);
    }
}
