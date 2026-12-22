/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class RecordingPort implements ClientPort {
    private final List<ViewEvent> events = new CopyOnWriteArrayList<>();

    public List<ViewEvent> events() {
        return List.copyOf(events);
    }

    @Override
    public void emit(ViewEvent event) {
        events.add(event);
    }

    @Override
    public void emitAndClose(ViewEvent event) {
        events.add(event);
    }

    @Override
    public void legacy(LegacyPacket packet) {
        throw new UnsupportedOperationException("Expected a view event, got " + packet);
    }

    @Override
    public void legacyAndClose(LegacyPacket packet) {
        throw new UnsupportedOperationException("Expected a view event, got " + packet);
    }
}
