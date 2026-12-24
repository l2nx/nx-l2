/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;

/**
 * What a slice has to do with the inventory of a player. One bean per slice, in no order.
 *
 * <p>A method stands for an event of the inventory, and only what must happen within that change belongs here.
 */
public interface PlayerInventoryHook {
    /** The item is about to leave the inventory, which still holds it. */
    default void leaves(Player player, Item item) {}

    /** Asked for whatever puts an item on, not only for the player. */
    default boolean allowsToPutOn(Player player) {
        return true;
    }

    default void weightChanged(Player player) {}

    /** Not before the player has entered the world. */
    default void wornChanged(Player player) {}
}
