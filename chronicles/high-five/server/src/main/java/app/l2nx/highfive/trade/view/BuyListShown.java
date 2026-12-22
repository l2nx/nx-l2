/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * What a customer can sell to a store.
 *
 * @param adena what the customer carries
 * @param items every row of the store in its order, also those the customer has nothing for
 */
public record BuyListShown(int ownerHandle, long adena, List<WantedItem> items) implements ViewEvent {
    public BuyListShown {
        items = List.copyOf(items);
    }
}
