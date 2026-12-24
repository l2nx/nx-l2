/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventory;

/** The arrows of a bow and the bolts of a crossbow, in the other hand of a player. */
final class Ammunition {
    private Ammunition() {}

    /** Into an empty hand it comes from the bag. @return {@code false} when there is none to shoot */
    static boolean takeInHand(Player player, Weapon weapon) {
        final PlayerInventory inventory = player.getInventory();
        Item ammunition = inventory.getPaperdollItem(Inventory.PAPERDOLL_LHAND);
        if (ammunition == null) {
            ammunition = weapon.isBow() ? inventory.findArrowForBow(weapon) : inventory.findBoltForCrossBow(weapon);
            if (ammunition != null) {
                inventory.setPaperdollItem(Inventory.PAPERDOLL_LHAND, ammunition);
                inventory.show(false);
            }
        }
        // A pending stack does not exist for gameplay: its last piece could not be destroyed after the shot.
        return (ammunition != null) && !ammunition.isPending();
    }

    static void useOne(Player player) {
        final PlayerInventory inventory = player.getInventory();
        final Item ammunition = inventory.getPaperdollItem(Inventory.PAPERDOLL_LHAND);
        if ((ammunition != null)
                && ItemTransfers.take(ItemProcessType.NONE, player, ammunition, 1, null)
                && (ammunition.getCount() > 0)) {
            return;
        }
        inventory.unEquipItemInSlot(Inventory.PAPERDOLL_LHAND);
        inventory.show(false);
    }
}
