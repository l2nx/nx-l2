/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.ShopTerms;
import java.util.List;
import lombok.Builder;

/**
 * The multisell a player has been shown last. A deal counts only against it.
 *
 * @param list the very object: a reload makes new ones
 * @param onlyOwnItems whether only what the player holds is offered
 * @param taxRate that the shown prices include
 */
@Builder(toBuilder = true)
public record MultisellWindow(
        ShopTerms terms, ListContainer list, boolean onlyOwnItems, double taxRate, List<MultisellOffer> offers) {
    public static final ComponentKey<MultisellWindow> KEY = ComponentKey.of(MultisellWindow.class);

    public MultisellWindow {
        offers = List.copyOf(offers);
    }
}
