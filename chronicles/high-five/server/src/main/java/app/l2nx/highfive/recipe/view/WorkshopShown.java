/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.recipe.WorkshopOffer;
import java.util.List;
import lombok.Builder;

/**
 * What a customer sees of a workshop.
 *
 * @param mp of the master
 * @param adena of the customer
 */
@Builder(toBuilder = true)
public record WorkshopShown(int masterHandle, int mp, int maxMp, long adena, List<WorkshopOffer> offers)
        implements ViewEvent {
    public WorkshopShown {
        offers = List.copyOf(offers);
    }
}
