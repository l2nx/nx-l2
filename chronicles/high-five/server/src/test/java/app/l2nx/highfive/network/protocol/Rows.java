/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** Asks one table of view events without its adapter. */
public final class Rows {
    private Rows() {}

    /** The packet of an event that is the same for every viewer. */
    public static Object packet(List<ViewMapping<?>> rows, ViewEvent event) {
        final ViewMapping<?> row = rows.stream()
                .filter(candidate -> candidate.event() == event.getClass())
                .findFirst()
                .orElseThrow();
        if (!row.isShared()) {
            throw new AssertionError(event.getClass().getSimpleName() + " is mapped for each viewer");
        }
        return row.map(event, null);
    }
}
