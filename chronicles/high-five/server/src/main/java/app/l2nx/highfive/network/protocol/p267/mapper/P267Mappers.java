/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public final class P267Mappers {
    private static final Set<Class<? extends ViewEvent>> DROPPED = Set.of();

    private final Map<Class<? extends ViewEvent>, OutboundMapper<?>> byType;

    public P267Mappers(List<OutboundMapper<?>> mappers) {
        byType = mappers.stream().collect(Collectors.toUnmodifiableMap(OutboundMapper::eventType, Function.identity()));
    }

    public Set<Class<? extends ViewEvent>> mapped() {
        return byType.keySet();
    }

    public Set<Class<? extends ViewEvent>> dropped() {
        return DROPPED;
    }

    @SuppressWarnings("unchecked")
    public ByteBuf serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc) {
        final OutboundMapper<ViewEvent> mapper = (OutboundMapper<ViewEvent>) byType.get(event.getClass());
        if (mapper == null) {
            if (!DROPPED.contains(event.getClass())) {
                viewer.connection()
                        .metrics()
                        .unsupported(
                                P267Adapter.ID, Direction.OUT, event.getClass().getName());
            }
            return null;
        }
        // Mapped before allocating, so a viewer whose client gets nothing costs no buffer.
        final Object packet = mapper.map(event, viewer);
        if (packet == null) {
            return null;
        }
        if (packet instanceof ServerPacket existing) {
            return existing.serialize(viewer, alloc);
        }
        return Frames.write(alloc, mapper.sizeHint(), frame -> {
            switch (packet) {
                case GameServerPacket record -> record.write(frame);
                case WirePacket record -> record.write(frame);
                default -> throw new IllegalStateException(mapper.getClass().getName() + " returned " + packet);
            }
            return true;
        });
    }
}
