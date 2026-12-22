/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.shop.MultisellOffer;
import java.util.List;
import lombok.Builder;

/** What a multisell offers the player, all of it: each protocol cuts it into its pages. */
@Builder(toBuilder = true)
public record MultisellShown(int listId, List<MultisellOffer> offers) implements ViewEvent {
    public MultisellShown {
        offers = List.copyOf(offers);
    }
}
