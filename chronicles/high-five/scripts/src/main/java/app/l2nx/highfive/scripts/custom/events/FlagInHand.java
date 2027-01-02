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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.managers.ItemManager;

/** The flag of a carrier. It is worn and never in the bag, so no save writes it and nobody keeps it when the server dies. */
public final class FlagInHand {
    private static final ComponentKey<Carried> CARRIED = ComponentKey.of(Carried.class);

    private FlagInHand() {}

    /** @return {@code false} when the player can hold no weapon now, as in formal wear */
    public static boolean take(Player carrier, int flagId) {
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
    public static void giveBack(Player carrier) {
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
