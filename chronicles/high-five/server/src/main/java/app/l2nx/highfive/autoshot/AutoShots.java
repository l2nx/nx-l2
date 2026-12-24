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
package app.l2nx.highfive.autoshot;

import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import java.util.function.IntPredicate;

/** The shots a player keeps on, for themselves and for their servitor: they are charged before each blow and cast. */
public final class AutoShots {
    private static final ComponentKey<InUse> IN_USE = ComponentKey.of(InUse.class);

    private AutoShots() {}

    private record InUse(IntLinkedOpenHashSet itemIds) {}

    public static void turnOn(Player player, int itemId) {
        InUse inUse = IN_USE.get(player);
        if (inUse == null) {
            inUse = new InUse(new IntLinkedOpenHashSet(1));
            IN_USE.attach(player, inUse);
        }
        inUse.itemIds().add(itemId);
    }

    /** @return {@code false} when they were not on, and the client is not told */
    public static boolean turnOff(Player player, int itemId) {
        final InUse inUse = IN_USE.get(player);
        if ((inUse == null) || !remove(player, inUse, itemId)) {
            return false;
        }
        player.tell(new AutoShotsSwitched(itemId, false));
        return true;
    }

    // Asked at each blow: most players have none, and what is not there is told fastest.
    private static boolean remove(Player player, InUse inUse, int itemId) {
        final boolean wasOn = inUse.itemIds().remove(itemId);
        if (inUse.itemIds().isEmpty()) {
            IN_USE.detach(player);
        }
        return wasOn;
    }

    public static boolean isOn(Player player, int itemId) {
        final InUse inUse = IN_USE.get(player);
        return (inUse != null) && inUse.itemIds().contains(itemId);
    }

    /** @return a copy, in the order they were turned on */
    public static IntList of(Player player) {
        final InUse inUse = IN_USE.get(player);
        return inUse == null ? IntLists.EMPTY_LIST : new IntArrayList(inUse.itemIds());
    }

    /** After a new list of shortcuts, with which the client gives them up. */
    public static void show(Player player) {
        of(player).forEach((int itemId) -> player.tell(new AutoShotsSwitched(itemId, true)));
    }

    /** A kind that is {@code null} is not charged. */
    public static void charge(Player player, ActionType soulshot, ActionType spiritshot) {
        final InUse inUse = IN_USE.get(player);
        if (inUse == null) {
            return;
        }
        // The handler of a shot may turn it off, so the walk runs over a copy.
        try (IntSnapshot shots = ScratchBuffers.intSnapshot(inUse.itemIds())) {
            for (int i = 0; i < shots.size(); i++) {
                final int itemId = shots.getInt(i);
                final Item item = player.getInventory().getItemByItemId(itemId);
                if (item != null) {
                    use(player, item, soulshot, spiritshot);
                } else if (player.getInventory().getItemByItemIdIncludingPending(itemId) == null) {
                    remove(player, inUse, itemId);
                }
            }
        }
    }

    private static void use(Player player, Item item, ActionType soulshot, ActionType spiritshot) {
        final ActionType action = item.getTemplate().getDefaultAction();
        if ((action == null) || ((action != soulshot) && (action != spiritshot))) {
            return;
        }
        final IItemHandler handler = ItemHandler.getInstance().getHandler(item.getEtcItem());
        if (handler != null) {
            handler.onItemUse(player, item, false);
        }
    }

    /** Turns them off, and the player reads it. */
    public static boolean giveUp(Player player, int itemId) {
        if (!turnOff(player, itemId)) {
            return false;
        }
        player.tell(MessageShown.builder(MessageKey.THE_AUTOMATIC_USE_OF_S1_HAS_BEEN_DEACTIVATED)
                .item(itemId)
                .build());
        return true;
    }

    public static void giveUp(Player player, IntPredicate which) {
        for (int itemId : of(player)) {
            if (which.test(itemId)) {
                giveUp(player, itemId);
            }
        }
    }
}
