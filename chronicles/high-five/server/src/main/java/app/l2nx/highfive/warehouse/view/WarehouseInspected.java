/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/**
 * The warehouse of a player or a clan a game master looks at.
 *
 * @param ownerName of the leader for a clan
 * @param adena in the warehouse
 */
public record WarehouseInspected(String ownerName, long adena, List<ItemView> items) implements ViewEvent {
    public WarehouseInspected {
        items = List.copyOf(items);
    }

    public static WarehouseInspected of(String ownerName, ItemContainer warehouse) {
        return new WarehouseInspected(
                ownerName,
                warehouse.getAdena(),
                warehouse.getItems().stream().map(ItemViews::of).toList());
    }
}
