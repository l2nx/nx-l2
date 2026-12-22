/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.warehouse.WarehouseKind;
import java.util.List;

/**
 * @param adena what the player carries
 * @param items what the warehouse holds
 */
public record WithdrawalShown(WarehouseKind kind, long adena, List<ItemView> items) implements ViewEvent {
    public WithdrawalShown {
        items = List.copyOf(items);
    }
}
