/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** What the player can have erased. */
public record DrawnHennasShown(long adena, List<HennaPrice> drawn) implements ViewEvent {
    public DrawnHennasShown {
        drawn = List.copyOf(drawn);
    }
}
