/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The items an attribute can be taken off, and what it costs. */
public record RemovableAttributesShown(List<Row> rows) implements ViewEvent {
    public RemovableAttributesShown {
        rows = List.copyOf(rows);
    }

    public record Row(int itemHandle, long price) {}
}
