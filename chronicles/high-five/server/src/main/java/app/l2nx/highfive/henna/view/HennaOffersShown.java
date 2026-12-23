/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** What the player can draw: only what it has a dye for. */
public record HennaOffersShown(long adena, List<HennaPrice> offers) implements ViewEvent {
    public HennaOffersShown {
        offers = List.copyOf(offers);
    }
}
