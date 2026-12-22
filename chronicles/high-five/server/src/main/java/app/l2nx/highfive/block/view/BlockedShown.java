/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The window with everybody the player has blocked. */
public record BlockedShown(List<String> names) implements ViewEvent {
    public BlockedShown {
        names = List.copyOf(names);
    }
}
