/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.shop.ShopTerms;
import lombok.Builder;

/**
 * What a player has been shown last. A deal counts only against it.
 *
 * @param list the very object: a reload makes new ones
 * @param taxPercent that the shown prices include
 */
@Builder(toBuilder = true)
public record ShopWindow(ShopTerms terms, BuyListHolder list, int taxPercent) {
    public static final ComponentKey<ShopWindow> KEY = ComponentKey.of(ShopWindow.class);
}
