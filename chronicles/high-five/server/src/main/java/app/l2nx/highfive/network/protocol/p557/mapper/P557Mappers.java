/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public final class P557Mappers {
    private final Map<Class<? extends ViewEvent>, OutboundMapper<?>> byType;

    public P557Mappers(List<OutboundMapper<?>> mappers) {
        byType = mappers.stream().collect(Collectors.toUnmodifiableMap(OutboundMapper::eventType, Function.identity()));
    }

    @SuppressWarnings("unchecked")
    public ByteBuf serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc) {
        final OutboundMapper<ViewEvent> mapper = (OutboundMapper<ViewEvent>) byType.get(event.getClass());
        final Object packet = (mapper == null) ? null : mapper.map(event, viewer);
        if (packet == null) {
            viewer.connection().metrics().unsupportedOutbound(P557Adapter.ID, event.getClass());
            return null;
        }
        return Frames.write(alloc, mapper.sizeHint(), frame -> {
            switch (packet) {
                case GameServerPacket known -> known.write(frame);
                case WirePacket missing -> missing.write(frame);
                default ->
                    throw new IllegalStateException(
                            "Not a packet: " + packet.getClass().getName());
            }
            return true;
        });
    }
}
