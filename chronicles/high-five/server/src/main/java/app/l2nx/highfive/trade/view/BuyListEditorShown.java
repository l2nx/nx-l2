/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/**
 * The window in which the owner says what the store buys.
 *
 * @param carried one item of each kind the owner carries: only such items can be asked for
 * @param asked the list of the last store, its items have no handle
 */
public record BuyListEditorShown(int ownerHandle, long adena, List<ItemView> carried, List<PricedItem> asked)
        implements ViewEvent {
    public BuyListEditorShown {
        carried = List.copyOf(carried);
        asked = List.copyOf(asked);
    }
}
