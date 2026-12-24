/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;

/** What the player may spend in the item mall. */
public record GamePointsShown(int playerHandle, long points) implements ViewEvent {
    public static GamePointsShown of(Player player) {
        return new GamePointsShown(
                player.getObjectId(),
                GeneralConfig.PRIME_SHOP_ITEM_ID == -1
                        ? player.getGamePoints()
                        : player.getInventory().getInventoryItemCount(GeneralConfig.PRIME_SHOP_ITEM_ID, -1));
    }
}
