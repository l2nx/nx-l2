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
 * The window in which a player sets up its workshop.
 *
 * @param recipeIds what it can offer
 * @param offers what it offered last time
 */
@Builder(toBuilder = true)
public record WorkshopEditorShown(
        int ownerHandle, long adena, boolean dwarven, List<Integer> recipeIds, List<WorkshopOffer> offers)
        implements ViewEvent {
    public WorkshopEditorShown {
        recipeIds = List.copyOf(recipeIds);
        offers = List.copyOf(offers);
    }
}
