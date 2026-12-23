/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;
import lombok.Builder;

/**
 * What a player can sell to a shop and take back from it.
 *
 * @param usedSlots of the player's inventory
 * @param refund the player names a row of it by its position
 * @param afterDeal whether a deal has just been made or refused, which closes the window
 */
@Builder(toBuilder = true)
public record ShopSellListShown(int usedSlots, List<Row> items, List<Row> refund, boolean afterDeal)
        implements ViewEvent {
    public ShopSellListShown {
        items = List.copyOf(items);
        refund = List.copyOf(refund);
    }

    /** @param price of one piece to sell, of the whole stack to take back */
    @Builder(toBuilder = true)
    public record Row(ItemView item, long price) {}
}
