/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.List;

/**
 * Every frame it returns follows the frame contract of {@code Frames} (header room first) and is owned by the
 * caller.
 */
public interface GameProtocolAdapter {
    String id();

    boolean accepts(int protocolVersion);

    /** The first outbound frame of a connection, sent in clear. */
    ByteBuf keyFrame(ByteBufAllocator alloc, byte[] key);

    ByteBuf pingFrame(ByteBufAllocator alloc, int pingId);

    ByteBuf serverCloseFrame(ByteBufAllocator alloc);

    /**
     * IO thread: the route of the frame's opcode, whatever the session state; the frame is left at the packet body.
     *
     * @return {@code null} for an unknown opcode
     */
    OpcodeTable.Entry lookup(ByteBuf frame);

    /** In sending order; empty when this client gets nothing for the event. */
    List<ByteBuf> serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc);

    /** Whether every client of this protocol gets the same frames for the event. */
    boolean sharesFrames(ViewEvent event);

    /** Whether every client of this protocol gets the same frame of the packet, which {@code serializeLegacy} then shares. */
    boolean sharesLegacy(LegacyPacket packet);

    ByteBuf serializeLegacy(LegacyPacket packet, GameClient viewer, ByteBufAllocator alloc);

    List<OpcodeTable.Route> inboundRoutes();
}
