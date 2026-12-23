/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.augmentation.view.AugmentationApplied;
import app.l2nx.highfive.block.view.BlockedShown;
import app.l2nx.highfive.character.view.CharacterNameChecked;
import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.character.view.WorldEntered;
import app.l2nx.highfive.enchant.view.EnchantScrollPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportTakenOut;
import app.l2nx.highfive.login.view.Authenticated;
import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import app.l2nx.highfive.reflection.view.ReentryLocksShown;
import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import app.l2nx.highfive.subclass.view.ClassesShown;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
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
public final class P267Mappers {
    // The High Five client does not know these, or gets them from legacy packets: the window of the blocked, the list
    // of
    // the own classes, key mapping, manor list, starting classes.
    private static final Set<Class<? extends ViewEvent>> DROPPED = Set.of(
            AugmentationApplied.class,
            Authenticated.class,
            BlockedShown.class,
            ChannelRoomsListed.class,
            CharacterNameChecked.class,
            ClassesShown.class,
            EnchantScrollPlaced.class,
            EnchantSupportTakenOut.class,
            StartingClassesShown.class,
            KeyMappingLoaded.class,
            ManorCastlesListed.class,
            ReentryLocksShown.class,
            WorldEntered.class);

    private final Map<Class<? extends ViewEvent>, ViewMapping<?>> byType;

    // TODO: the mappers that are classes of their own go once every slice has its table.
    @Autowired
    P267Mappers(List<OutboundMapper<?>> mappers, List<P267Table> tables) {
        byType = Stream.concat(
                        mappers.stream().<ViewMapping<?>>map(P267Mappers::row),
                        tables.stream().flatMap(table -> table.rows().stream()))
                .collect(Collectors.toUnmodifiableMap(ViewMapping::event, Function.identity()));
    }

    public P267Mappers(List<OutboundMapper<?>> mappers) {
        this(mappers, List.of());
    }

    private static <E extends ViewEvent> ViewMapping<E> row(OutboundMapper<E> mapper) {
        final ViewMapping<E> row = mapper instanceof SharedMapper<E> shared
                ? shared(shared.eventType(), shared::map)
                : perViewer(mapper.eventType(), mapper::map);
        return row.sizeHint(mapper.sizeHint());
    }

    public Set<Class<? extends ViewEvent>> mapped() {
        return byType.keySet();
    }

    public Set<Class<? extends ViewEvent>> dropped() {
        return DROPPED;
    }

    public Object frameVariant(ViewEvent event, GameClient viewer) {
        final ViewMapping<?> mapping = byType.get(event.getClass());
        return (mapping == null) ? null : mapping.variant(event, viewer);
    }

    public List<ByteBuf> serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc) {
        final ViewMapping<?> mapping = byType.get(event.getClass());
        if (mapping == null) {
            if (!DROPPED.contains(event.getClass())) {
                viewer.connection().metrics().unsupportedOutbound(P267Adapter.ID, event.getClass());
            }
            return List.of();
        }
        // Mapped before allocating, so a viewer whose client gets nothing costs no buffer.
        final Object packet = mapping.map(event, viewer);
        if (packet == null) {
            return List.of();
        }
        if (packet instanceof List<?> several) {
            return frames(several, mapping, viewer, alloc);
        }
        final ByteBuf frame = frame(packet, mapping, viewer, alloc);
        return frame == null ? List.of() : List.of(frame);
    }

    private static List<ByteBuf> frames(
            List<?> packets, ViewMapping<?> mapping, GameClient viewer, ByteBufAllocator alloc) {
        final List<ByteBuf> frames = new ArrayList<>(packets.size());
        try {
            for (Object packet : packets) {
                final ByteBuf frame = frame(packet, mapping, viewer, alloc);
                if (frame != null) {
                    frames.add(frame);
                }
            }
        } catch (RuntimeException e) {
            frames.forEach(ByteBuf::release);
            throw e;
        }
        return frames;
    }

    /** {@code null} for a viewer that is gone. */
    private static ByteBuf frame(Object packet, ViewMapping<?> mapping, GameClient viewer, ByteBufAllocator alloc) {
        if (packet instanceof ServerPacket existing) {
            return existing.serialize(viewer, alloc);
        }
        return Frames.write(alloc, mapping.sizeHint(), frame -> {
            switch (packet) {
                case GameServerPacket record -> record.write(frame);
                case WirePacket record -> record.write(frame);
                default ->
                    throw new IllegalStateException(
                            "Not a packet for " + mapping.event().getName() + ": " + packet);
            }
            return true;
        });
    }
}
