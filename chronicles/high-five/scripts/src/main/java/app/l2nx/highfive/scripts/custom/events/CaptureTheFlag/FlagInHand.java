/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.ItemManager;

/** The flag of a carrier. It is worn and never in the bag, so no save writes it and nobody keeps it when the server dies. */
final class FlagInHand {
    private FlagInHand() {}

    static void take(Player carrier, int flagId) {
        carrier.getInventory().equipItem(ItemManager.createItem(ItemProcessType.PICKUP, flagId, 1, carrier, null));
    }

    static void giveBack(Player carrier, int flagId) {
        final Item worn = carrier.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
        if ((worn != null) && (worn.getId() == flagId)) {
            carrier.getInventory().unEquipItemInSlot(Inventory.PAPERDOLL_RHAND);
            ItemManager.destroyItem(ItemProcessType.DESTROY, worn, carrier, null);
        }
    }
}
