/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public final class P557Mappers {
    private final Map<Class<? extends ViewEvent>, ViewMapping<?>> byType;

    // TODO: the mappers that are classes of their own go once every slice has its table.
    @Autowired
    P557Mappers(List<OutboundMapper<?>> mappers, List<P557Table> tables) {
        byType = Stream.concat(
                        mappers.stream().<ViewMapping<?>>map(P557Mappers::row),
                        tables.stream().flatMap(table -> table.rows().stream()))
                .collect(Collectors.toUnmodifiableMap(ViewMapping::event, Function.identity()));
    }

    public P557Mappers(List<OutboundMapper<?>> mappers) {
        this(mappers, List.of());
    }

    private static <E extends ViewEvent> ViewMapping<E> row(OutboundMapper<E> mapper) {
        return shared(mapper.eventType(), mapper::map).sizeHint(mapper.sizeHint());
    }

    public Set<Class<? extends ViewEvent>> mapped() {
        return byType.keySet();
    }

    /** An event without a mapping counts as shared: it is counted as unsupported once, not once per viewer. */
    public boolean sharesFrames(ViewEvent event) {
        final ViewMapping<?> mapping = byType.get(event.getClass());
        return (mapping == null) || mapping.isShared();
    }

    public List<ByteBuf> serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc) {
        final ViewMapping<?> mapping = byType.get(event.getClass());
        final Object packet = (mapping == null) ? null : mapping.map(event, viewer);
        if (packet == null) {
            viewer.connection().metrics().unsupportedOutbound(P557Adapter.ID, event.getClass());
            return List.of();
        }
        final List<?> packets = packet instanceof List<?> several ? several : List.of(packet);
        final List<ByteBuf> frames = new ArrayList<>(packets.size());
        try {
            packets.forEach(one -> frames.add(frame(one, mapping.sizeHint(), alloc)));
        } catch (RuntimeException e) {
            frames.forEach(ByteBuf::release);
            throw e;
        }
        return frames;
    }

    private static ByteBuf frame(Object packet, int sizeHint, ByteBufAllocator alloc) {
        return Frames.write(alloc, sizeHint, frame -> {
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
