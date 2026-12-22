/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/**
 * The window in which the owner puts items on sale.
 *
 * @param notOnSale what the owner could still sell
 * @param onSale the list of the last store
 */
public record SellListEditorShown(
        int ownerHandle, boolean soldAsAWhole, long adena, List<ItemView> notOnSale, List<PricedItem> onSale)
        implements ViewEvent {
    public SellListEditorShown {
        notOnSale = List.copyOf(notOnSale);
        onSale = List.copyOf(onSale);
    }
}
