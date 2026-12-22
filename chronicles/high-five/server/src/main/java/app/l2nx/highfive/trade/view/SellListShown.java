/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * What a customer can buy from a store.
 *
 * @param adena what the customer carries
 */
public record SellListShown(int ownerHandle, boolean soldAsAWhole, long adena, List<PricedItem> items)
        implements ViewEvent {
    public SellListShown {
        items = List.copyOf(items);
    }
}
