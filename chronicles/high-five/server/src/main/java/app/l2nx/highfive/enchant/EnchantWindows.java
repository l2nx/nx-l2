/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.enchant.model.ScrollWindow;
import app.l2nx.highfive.enchant.model.StoneWindow;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;

/** The two enchant windows of a player: one opened by an enchant scroll, one by an attribute stone. */
public final class EnchantWindows {
    private EnchantWindows() {}

    public static void openWithScroll(Player player, Item scroll) {
        ScrollWindow.KEY.attach(player, new ScrollWindow(scroll.getObjectId()));
    }

    public static void openWithStone(Player player, Item stone) {
        StoneWindow.KEY.attach(player, new StoneWindow(stone.getObjectId()));
    }

    public static boolean isScrollOpen(Player player) {
        return ScrollWindow.KEY.get(player) != null;
    }

    public static boolean isAnyOpen(Player player) {
        return isScrollOpen(player) || (StoneWindow.KEY.get(player) != null);
    }

    /** The item to enchant is in the window: until it closes, the player may not start another deal with items. */
    public static boolean isEnchanting(Player player) {
        final ScrollWindow window = ScrollWindow.KEY.get(player);
        return (window != null) && (window.getTargetPlacedAt() != 0);
    }

    public static boolean isTargetPlacedBefore(Player player, long gameMillis) {
        return isEnchanting(player) && (ScrollWindow.KEY.get(player).getTargetPlacedAt() <= gameMillis);
    }

    /** The item may not leave the player: it is a scroll, a support item or a stone in an open window. */
    public static boolean holds(Player player, int item) {
        final ScrollWindow scrolls = ScrollWindow.KEY.get(player);
        if ((scrolls != null) && ((scrolls.getScroll() == item) || (scrolls.getSupport() == item))) {
            return true;
        }
        final StoneWindow stones = StoneWindow.KEY.get(player);
        return (stones != null) && (stones.getStone() == item);
    }

    /** @return {@code null} when the window is closed */
    public static Item scrollOf(Player player) {
        final ScrollWindow window = ScrollWindow.KEY.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getScroll());
    }

    /** @return {@code null} when no support item is in the window */
    public static Item supportOf(Player player) {
        final ScrollWindow window = ScrollWindow.KEY.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getSupport());
    }

    /** @return {@code null} when the window is closed */
    public static Item stoneOf(Player player) {
        final StoneWindow window = StoneWindow.KEY.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getStone());
    }

    /** The scroll window is open. */
    public static void placeTarget(Player player, long gameMillis) {
        ScrollWindow.KEY.get(player).setTargetPlacedAt(gameMillis);
    }

    /** The scroll window is open. */
    public static void placeSupport(Player player, Item support) {
        ScrollWindow.KEY.get(player).setSupport(support.getObjectId());
    }

    /** The scroll window is open. */
    public static void removeSupport(Player player) {
        ScrollWindow.KEY.get(player).setSupport(0);
    }

    public static void closeScroll(Player player) {
        ScrollWindow.KEY.detach(player);
    }

    public static void closeStone(Player player) {
        StoneWindow.KEY.detach(player);
    }

    /** The item left the inventory: a window closes without its scroll or stone. */
    public static void takeOut(Player player, int item) {
        final ScrollWindow scrolls = ScrollWindow.KEY.get(player);
        if (scrolls != null) {
            if (scrolls.getScroll() == item) {
                closeScroll(player);
            } else if (scrolls.getSupport() == item) {
                removeSupport(player);
            }
        }
        final StoneWindow stones = StoneWindow.KEY.get(player);
        if ((stones != null) && (stones.getStone() == item)) {
            closeStone(player);
        }
    }
}
