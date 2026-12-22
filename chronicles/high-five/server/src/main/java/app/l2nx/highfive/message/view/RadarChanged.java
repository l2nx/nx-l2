/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** What the radar and the map of the client show of a place. */
@Builder(toBuilder = true)
public record RadarChanged(Change change, int x, int y, int z) implements ViewEvent {
    public enum Change {
        /** An arrow points the way. */
        ARROW_SHOWN,
        ARROW_REMOVED,
        /** A flag on the map. */
        FLAG_SHOWN,
        FLAGS_REMOVED
    }
}
