/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * A row of a slice's table in one client protocol: what its client gets for a view event. Runs on the emitting thread and is
 * free of side effects, except recording the session-local mail numbers it issues.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ViewMapping<E extends ViewEvent> {
    private static final int DEFAULT_SIZE_HINT = 64;

    private final Class<E> event;
    private final BiFunction<? super E, GameClient, ?> packet;
    private final BooleanSupplier shared;
    private final int sizeHint;

    /**
     * Every viewer gets the same bytes: mapped and serialized once for all of them, so never a {@code ServerPacket} that
     * depends on its receiver.
     */
    public static <E extends ViewEvent> ViewMapping<E> shared(Class<E> event, Function<? super E, ?> packet) {
        return new ViewMapping<>(event, (shown, viewer) -> packet.apply(shown), () -> true, DEFAULT_SIZE_HINT);
    }

    /** Mapped and serialized again for each viewer. */
    public static <E extends ViewEvent> ViewMapping<E> perViewer(
            Class<E> event, BiFunction<? super E, GameClient, ?> packet) {
        return new ViewMapping<>(event, packet, () -> false, DEFAULT_SIZE_HINT);
    }

    /** For bytes that depend on the viewer only as the server is configured now. */
    public ViewMapping<E> sharedWhen(BooleanSupplier condition) {
        return new ViewMapping<>(event, packet, condition, sizeHint);
    }

    /** For a frame that is usually larger than the default buffer. */
    public ViewMapping<E> sizeHint(int bytes) {
        return new ViewMapping<>(event, packet, shared, bytes);
    }

    public Class<E> event() {
        return event;
    }

    public boolean isShared() {
        return shared.getAsBoolean();
    }

    public int sizeHint() {
        return sizeHint;
    }

    /**
     * @return a packet, or a {@code List} of them sent in order: records, in p267 an existing {@code ServerPacket} too.
     *     {@code null} means in p267 that this viewer gets nothing, in p557 that its client cannot be shown the event yet,
     *     which is counted as unsupported
     */
    public Object map(ViewEvent shown, GameClient viewer) {
        return packet.apply(event.cast(shown), viewer);
    }
}
