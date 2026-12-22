/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * The whole inventory of a player, quest items included.
 *
 * @param player the handle of the player
 * @param opens whether the window opens, or only its content is new
 * @param block {@code null} when every item may be used
 */
public record InventoryShown(int player, List<ItemView> items, InventoryTotals totals, boolean opens, Block block)
        implements ViewEvent {
    public InventoryShown {
        items = List.copyOf(items);
    }

    /** @param allows whether only these item templates may be used, or all but these */
    public record Block(boolean allows, List<Integer> itemTemplateIds) {
        public Block {
            itemTemplateIds = List.copyOf(itemTemplateIds);
            if (itemTemplateIds.isEmpty()) {
                throw new IllegalArgumentException("A block without items is no block");
            }
        }
    }
}
