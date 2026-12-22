/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * What a shop sells.
 *
 * @param usedSlots of the player's inventory
 * @param listed the products of the list, those sold out included
 */
@Builder(toBuilder = true)
public record ShopOffersShown(int listId, long adena, int usedSlots, int listed, List<Offer> offers)
        implements ViewEvent {
    public ShopOffersShown {
        offers = List.copyOf(offers);
    }

    /**
     * @param count left of a limited stock, else 0
     * @param price of one piece, all taxes included
     */
    @Builder(toBuilder = true)
    public record Offer(int itemTemplateId, long count, long price) {}
}
