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
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.PlayerInventoryHook;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.util.LocationUtil;
import org.springframework.stereotype.Component;

/** The store a player sits in: it sells, buys, crafts for others, or its owner is still filling the list. */
@Component
public class PrivateStores implements PlayerInventoryHook {
    private static final ComponentKey<PrivateStore> PRIVATE_STORE = ComponentKey.of(PrivateStore.class);

    /** @return {@code NONE} without a store, {@code BUY_MANAGE} or {@code SELL_MANAGE} while the owner fills the list */
    public static PrivateStoreType kindOf(Player player) {
        final PrivateStore store = PRIVATE_STORE.get(player);
        return store == null ? PrivateStoreType.NONE : store.kind();
    }

    /** What it wears may be what it sells. */
    @Override
    public boolean allowsToPutOn(Player player) {
        return !isOpen(player);
    }

    /** The player has a store, though maybe not ready for customers: the owner may still fill the list. */
    public static boolean isOpen(Player player) {
        return PRIVATE_STORE.get(player) != null;
    }

    /** Replaces the store the player has now and ends a sale of buffs. */
    public static void open(Player player, PrivateStoreType kind) {
        BuffSales.close(player);
        PRIVATE_STORE.attach(player, new PrivateStore(kind));
    }

    /**
     * The owner stands up, unless nobody plays the character any more.
     *
     * <p>Published also for a player without a store: a hit closes the work of a crafter too, who has none, and an offline
     * crafter leaves the world by this event like an offline seller.
     */
    public static void close(Player player) {
        BuffSales.close(player);
        PRIVATE_STORE.detach(player);
        if (!player.isInOfflineMode()) {
            Postures.standUp(player);
        }
        DomainEvents.publish(new PrivateStoreClosed(player));
    }

    /** Of all the reasons for a refusal the player is told here only about the place. */
    public static boolean mayOpenHere(Player player) {
        if (player.isInsideZone(ZoneId.NO_STORE) || isTooCloseToAnother(player)) {
            player.getPort().emit(MessageShown.of(MessageKey.PRIVATE_STORE_NOT_HERE));
            return false;
        }
        return !player.isAlikeDead()
                && !OlympiadMatches.isInArena(player)
                && !player.isMounted()
                && !player.isCastingNow();
    }

    private static boolean isTooCloseToAnother(Player player) {
        return World.getFirstVisibleObject(
                        player,
                        Creature.class,
                        other -> (other.getMinShopDistance() > 0)
                                && LocationUtil.checkIfInRange(other.getMinShopDistance(), player, other, true))
                != null;
    }

    private record PrivateStore(PrivateStoreType kind) {}
}
