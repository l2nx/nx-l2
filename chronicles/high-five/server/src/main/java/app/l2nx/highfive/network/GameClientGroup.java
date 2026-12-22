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
    // Each a GameClientAdapter; not copied, since a crowd of n holds n * n of these.
    private final ClientPort[] members;
    private final GameProtocolAdapter protocol;
    private final OutboundGroup outbound;

    private GameClientGroup(ClientPort[] members) {
        this.members = members;
        protocol = connection(members[0]).adapter();
        outbound = new OutboundGroup(Arrays.stream(members)
                .map(member -> connection(member).outbound())
                .toList());
    }

    /** @return {@code null} for a port that serves no connection: it is in no group */
    public static Lane laneOf(ClientPort port) {
        return port instanceof GameClientAdapter adapter
                ? new Lane(
                        adapter.connection().outbound().lane(),
                        adapter.connection().adapter())
                : null;
    }

    /**
     * One port for all of the clients that are still in the lane; the others have left their players.
     *
     * @param ports never changed again
     */
    public static ClientPort of(Lane lane, ClientPort[] ports) {
        final ClientPort[] members = Arrays.stream(ports).allMatch(lane::has)
                ? ports
                : Arrays.stream(ports).filter(lane::has).toArray(ClientPort[]::new);
        return switch (members.length) {
            case 0 -> ClientPort.DETACHED;
            case 1 -> members[0];
            default -> new GameClientGroup(members);
        };
    }

    @Override
    public void emit(ViewEvent event) {
        for (ClientPort member : members) {
            member.emit(event);
        }
    }

    @Override
    public void emitShared(Broadcast broadcast) {
        final OutboundHandoff handoff = GameClientAdapter.handoff();
        if (!open(handoff)) {
            for (ClientPort member : members) {
                member.emitShared(broadcast);
            }
            return;
        }
        for (ClientPort member : members) {
            final List<ByteBuf> frames = ((GameClientAdapter) member).sharedFrames(broadcast);
            if (frames == null) {
                emit(broadcast.event());
                return;
            }
            // Empty for a client on its way out: the next one is asked.
            if (!frames.isEmpty()) {
                connection(member).metrics().viewEventSent(broadcast.event().getClass(), members.length);
                for (int i = 0; i < frames.size(); i++) {
                    outbound.send(Frames.share(frames.get(i)), handoff);
                }
                return;
            }
        }
    }

    @Override
    public void emitAndClose(ViewEvent event) {
        for (ClientPort member : members) {
            member.emitAndClose(event);
        }
    }

    @Override
    public void legacy(LegacyPacket packet) {
        final OutboundHandoff handoff = GameClientAdapter.handoff();
        if (!open(handoff) || !protocol.sharesLegacy(packet)) {
            for (ClientPort member : members) {
                member.legacy(packet);
            }
            return;
        }
        final GameConnection any = connection(members[0]);
        any.metrics().legacyPackets(packet.getClass(), Direction.OUT, members.length);
        for (ClientPort member : members) {
            final ByteBuf frame =
                    protocol.serializeLegacy(packet, connection(member).client(), any.alloc());
            if (frame != null) {
                outbound.send(frame, handoff);
                return;
            }
        }
    }

    @Override
    public void legacyAndClose(LegacyPacket packet) {
        for (ClientPort member : members) {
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

        private boolean has(ClientPort port) {
            return equals(laneOf(port));
        }
    }
}
