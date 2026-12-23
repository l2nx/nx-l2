/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.ItemManager;

/** The flag of a carrier. It is worn and never in the bag, so no save writes it and nobody keeps it when the server dies. */
final class FlagInHand {
    private static final ComponentKey<Carried> CARRIED = ComponentKey.of(Carried.class);

    private FlagInHand() {}

    /** @return {@code false} when the player can hold no weapon now, as in formal wear */
    static boolean take(Player carrier, int flagId) {
        final Item flag = ItemManager.createItem(ItemProcessType.PICKUP, flagId, 1, carrier, null);
        carrier.getInventory().equipItem(flag);
        CARRIED.attach(carrier, new Carried(flag));
        if (inHand(carrier) == flag) {
            return true;
        }

        giveBack(carrier);
        return false;
    }

    /** Also a flag that something has struck out of the hand. */
    static void giveBack(Player carrier) {
        final Carried carried = CARRIED.get(carrier);
        if (carried == null) {
            return;
        }

        CARRIED.detach(carrier);
        if (inHand(carrier) == carried.flag()) {
            carrier.getInventory().unEquipItemInSlot(Inventory.PAPERDOLL_RHAND);
        }
        ItemManager.destroyItem(ItemProcessType.DESTROY, carried.flag(), carrier, null);
    }

    private static Item inHand(Player carrier) {
        return carrier.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
    }

    private record Carried(Item flag) {}
}
