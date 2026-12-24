/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.network.channel.outbound.OutboundGroup;
import app.l2nx.network.channel.outbound.OutboundHandoff;
import app.l2nx.network.channel.outbound.OutboundLane;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;

/**
 * Clients of one protocol on one event loop: a frame they share is handed over once for all of them, so a broadcast costs
 * the world loop an entry per event loop, not one per viewer.
 */
public final class GameClientGroup implements ClientPort {
    // Each a GameClientAdapter.
    private ClientPort[] members;
    private int size;
    private final GameProtocolAdapter protocol;
    private final OutboundGroup outbound;

    /** @param members all of one {@link Lane}, at least one; the array belongs to the group from now on */
    public GameClientGroup(ClientPort[] members) {
        this.members = members;
        size = members.length;
        protocol = connection(members[0]).adapter();
        final OutboundQueue[] queues = new OutboundQueue[size];
        for (int i = 0; i < size; i++) {
            queues[i] = connection(members[i]).outbound();
        }
        outbound = new OutboundGroup(Arrays.asList(queues));
    }

    /** @param member of the same {@link Lane} */
    public void add(ClientPort member) {
        if (size == members.length) {
            members = Arrays.copyOf(members, OutboundGroup.grown(size));
        }
        members[size++] = member;
        outbound.add(connection(member).outbound());
    }

    /** @param index in the order the members were added; those behind it move up */
    public void remove(int index) {
        if (OutboundGroup.FORM == 0) {
            System.arraycopy(members, index + 1, members, index, size - index - 1);
        } else {
            members[index] = members[size - 1];
        }
        members[--size] = null;
        outbound.remove(index);
    }

    // To send to each by itself may close a session, and that takes it out of the group.
    private ClientPort[] each() {
        return Arrays.copyOf(members, size);
    }

    /** @return {@code null} for a port that serves no connection: it is in no group */
    public static Lane laneOf(ClientPort port) {
        return port instanceof GameClientAdapter adapter
                ? new Lane(
                        adapter.connection().outbound().lane(),
                        adapter.connection().adapter())
                : null;
    }

    @Override
    public void emit(ViewEvent event) {
        for (ClientPort member : each()) {
            member.emit(event);
        }
    }

    @Override
    public void emitShared(Broadcast broadcast) {
        final OutboundHandoff handoff = GameClientAdapter.handoff();
        if (!open(handoff)) {
            for (ClientPort member : each()) {
                member.emitShared(broadcast);
            }
            return;
        }
        for (int at = 0; at < size; at++) {
            final GameClientAdapter member = (GameClientAdapter) members[at];
            final List<ByteBuf> frames = member.sharedFrames(broadcast);
            if (frames == null) {
                emit(broadcast.event());
                return;
            }
            // Empty for a client on its way out: the next one is asked.
            if (!frames.isEmpty()) {
                connection(member).metrics().viewEventSent(broadcast.event().getClass(), size);
                for (int i = 0; i < frames.size(); i++) {
                    outbound.send(Frames.share(frames.get(i)), handoff);
                }
                return;
            }
        }
    }

    @Override
    public void emitAndClose(ViewEvent event) {
        for (ClientPort member : each()) {
            member.emitAndClose(event);
        }
    }

    @Override
    public void legacy(LegacyPacket packet) {
        final OutboundHandoff handoff = GameClientAdapter.handoff();
        if (!open(handoff) || !protocol.sharesLegacy(packet)) {
            for (ClientPort member : each()) {
                member.legacy(packet);
            }
            return;
        }
        final GameConnection any = connection(members[0]);
        any.metrics().legacyPackets(packet.getClass(), Direction.OUT, size);
        for (int at = 0; at < size; at++) {
            final ByteBuf frame =
                    protocol.serializeLegacy(packet, connection(members[at]).client(), any.alloc());
            if (frame != null) {
                outbound.send(frame, handoff);
                return;
            }
        }
    }

    @Override
    public void legacyAndClose(LegacyPacket packet) {
        for (ClientPort member : each()) {
            member.legacyAndClose(packet);
        }
    }

    private static boolean open(OutboundHandoff handoff) {
        return (handoff != null) && handoff.isOpen();
    }

    private static GameConnection connection(ClientPort member) {
        return ((GameClientAdapter) member).connection();
    }

    /** What clients share that get a frame together. Holds none of them, so it may outlive them all. */
    public record Lane(OutboundLane eventLoop, GameProtocolAdapter protocol) {
        /** Asked for every pair of a crowd that comes or goes, where the generated one took a third of the time (JFR). */
        @Override
        public boolean equals(Object other) {
            return other instanceof Lane lane && protocol == lane.protocol && eventLoop.equals(lane.eventLoop);
        }

        @Override
        public int hashCode() {
            return eventLoop.hashCode();
        }
    }
}
