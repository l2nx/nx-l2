/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

public final class WornItems {
    private WornItems() {}

    /** Takes a worn item off and tells the player. */
    public static void takeOff(Player player, Item item) {
        player.getInventory().takeOff(item);
        player.tell(
                item.isEnchanted()
                        ? MessageShown.builder(MessageKey.THE_EQUIPMENT_S1_S2_HAS_BEEN_REMOVED)
                                .number(item.getEnchantLevel())
                                .item(item.getId())
                                .build()
                        : MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED)
                                .item(item.getId())
                                .build());
    }
}
