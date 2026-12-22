/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267MailNumbers;

/**
 * Called for each viewer of the event unless it {@link #sharesFrames}. Runs on the emitting thread and must be free of
 * side effects, except recording the session-local mail numbers it issues ({@link P267MailNumbers}).
 */
public interface OutboundMapper<E extends ViewEvent> {
    Class<E> eventType();

    /**
     * One of three, which share no type: a {@code GameServerPacket} of l2-protocol, a {@code WirePacket} l2-protocol
     * lacks, or an existing {@code ServerPacket}, the cheapest way to keep a ported feature in this client until p557
     * replaces it. A {@code ServerPacket} is only written: its {@code runImpl} does not run.
     *
     * @return {@code null} when this viewer's client gets nothing for the event
     */
    Object map(E event, GameClient viewer);

    /** Whether every viewer gets the same bytes, as the server is configured now. */
    default boolean sharesFrames() {
        return false;
    }

    default int sizeHint() {
        return 64;
    }
}
