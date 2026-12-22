/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.network.channel.outbound.OutboundHandoff;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import java.util.List;

/**
 * Serializes through the connection's adapter on the calling thread; before the handshake chose an adapter there is
 * nothing a client could read, so output is dropped.
 */
public final class GameClientAdapter implements ClientPort {
    private final GameConnection connection;

    public GameClientAdapter(GameConnection connection) {
        this.connection = connection;
    }

    @Override
    public void emit(ViewEvent event) {
        final List<ByteBuf> frames = serialize(event);
        if (frames.isEmpty()) {
            return;
        }
        connection.metrics().viewEventSent(event.getClass(), 1);
        final OutboundHandoff handoff = handoff();
        for (ByteBuf frame : frames) {
            connection.outbound().send(frame, handoff);
        }
    }

    @Override
    public void emitShared(Broadcast broadcast) {
        final List<ByteBuf> frames = sharedFrames(broadcast);
        if (frames == null) {
            emit(broadcast.event());
            return;
        }
        if (frames.isEmpty()) {
            return;
        }
        connection.metrics().viewEventSent(broadcast.event().getClass(), 1);
        final OutboundHandoff handoff = handoff();
        // By index: an iterator per receiver would be garbage.
        for (int i = 0; i < frames.size(); i++) {
            connection.outbound().send(Frames.share(frames.get(i)), handoff);
        }
    }

    /** Kept by the broadcast; {@code null} when each client of this protocol gets frames of its own. */
    List<ByteBuf> sharedFrames(Broadcast broadcast) {
        final GameProtocolAdapter adapter = connection.adapter();
        final Object variant = (adapter == null) ? null : adapter.frameVariant(broadcast.event(), connection.client());
        if (variant == null) {
            return null;
        }
        List<ByteBuf> frames = broadcast.frames(adapter, variant);
        if (frames == null) {
            frames = serialize(broadcast.event());
            broadcast.keep(adapter, variant, frames);
        }
        return frames;
    }

    @Override
    public void emitAndClose(ViewEvent event) {
        final List<ByteBuf> frames = serialize(event);
        if (frames.isEmpty()) {
            connection.outbound().closeBehind(handoff());
            return;
        }
        connection.metrics().viewEventSent(event.getClass(), 1);
        frames.subList(0, frames.size() - 1)
                .forEach(frame -> connection.outbound().send(frame, handoff()));
        connection.outbound().sendAndClose(frames.getLast(), handoff());
    }

    @Override
    public void legacy(LegacyPacket packet) {
        final ByteBuf frame = serializeLegacy(packet);
        if (frame != null) {
            connection.outbound().send(frame, handoff());
        }
    }

    @Override
    public void legacyAndClose(LegacyPacket packet) {
        final ByteBuf frame = serializeLegacy(packet);
        if (frame == null) {
            connection.outbound().closeBehind(handoff());
            return;
        }
        connection.outbound().sendAndClose(frame, handoff());
    }

    @Override
    public long unsentBytes() {
        return connection.outbound().pendingBytes();
    }

    GameConnection connection() {
        return connection;
    }

    static OutboundHandoff handoff() {
        final Loop loop = Loop.current();
        return loop == null ? null : loop.networkHandoff().outbound();
    }

    private List<ByteBuf> serialize(ViewEvent event) {
        final GameProtocolAdapter adapter = connection.adapter();
        if (adapter == null) {
            return List.of();
        }
        final List<ByteBuf> frames = adapter.serialize(event, connection.client(), connection.alloc());
        if (!frames.isEmpty()) {
            connection.metrics().viewEventWritten(event.getClass());
        }
        return frames;
    }

    private ByteBuf serializeLegacy(LegacyPacket packet) {
        final GameProtocolAdapter adapter = connection.adapter();
        if (adapter == null) {
            return null;
        }
        connection.metrics().legacyPacket(packet.getClass(), Direction.OUT);
        return adapter.serializeLegacy(packet, connection.client(), connection.alloc());
    }
}
