/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;

/** An item that is more than an item: its own slice says who may pick it up, and what comes of it. */
public interface PickUpRule {
    boolean covers(int itemTemplateId);

    /**
     * Asked last, while the item still lies there. It may get the player ready, as off a mount.
     *
     * @return {@code null} when the player may
     */
    ViewEvent refusal(Player player, Item item);

    /** The item lies in the bag of the player. */
    void pickedUp(Player player, Item item);
}
