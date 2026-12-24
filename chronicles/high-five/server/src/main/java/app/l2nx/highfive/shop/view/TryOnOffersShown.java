/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * What a merchant lets the player try on.
 *
 * @param price of every single one
 */
@Builder(toBuilder = true)
public record TryOnOffersShown(int listId, long adena, long price, List<Integer> itemTemplateIds) implements ViewEvent {
    public TryOnOffersShown {
        itemTemplateIds = List.copyOf(itemTemplateIds);
    }
}
