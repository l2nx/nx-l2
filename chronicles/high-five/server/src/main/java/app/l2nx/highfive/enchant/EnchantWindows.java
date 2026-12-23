/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventoryHook;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;

/** The two enchant windows of a player: one opened by an enchant scroll, one by an attribute stone. */
@Component
public class EnchantWindows implements PlayerInventoryHook {
    private static final ComponentKey<StoneWindow> STONE_WINDOW = ComponentKey.of(StoneWindow.class);
    private static final ComponentKey<ScrollWindow> SCROLL_WINDOW = ComponentKey.of(ScrollWindow.class);

    private static final int BAR_MILLIS = 2_000;
    // Shorter than any player takes between two enchants, or after a scroll is put in.
    private static final int REST_MILLIS = 500;

    public static void openWithScroll(Player player, Item scroll) {
        SCROLL_WINDOW.attach(player, new ScrollWindow(scroll.getObjectId()));
    }

    /** The scroll is put in and not used, so the next enchant waits as after another one. */
    public static void openWithoutUse(Player player, Item scroll, long gameMillis) {
        openWithScroll(player, scroll);
        SCROLL_WINDOW.require(player).setRestsSince(gameMillis);
    }

    public static void openWithStone(Player player, Item stone) {
        STONE_WINDOW.attach(player, new StoneWindow(stone.getObjectId()));
    }

    public static boolean isScrollOpen(Player player) {
        return SCROLL_WINDOW.get(player) != null;
    }

    /** The item to enchant is in the window: until it closes, the player may not start another deal with items. */
    public static boolean isEnchanting(Player player) {
        final ScrollWindow window = SCROLL_WINDOW.get(player);
        return (window != null) && (window.getTargetPlacedAt() != 0);
    }

    /** The client of High Five fills a bar once the item is in, and only then lets the player go on. */
    public static boolean isBarFull(Player player) {
        return isEnchanting(player)
                && (SCROLL_WINDOW.require(player).getTargetPlacedAt() <= (ClockBridge.gameMillis() - BAR_MILLIS));
    }

    /** The item may not leave the player: it is a scroll, a support item or a stone in an open window. */
    public static boolean holds(Player player, int item) {
        final ScrollWindow scrolls = SCROLL_WINDOW.get(player);
        if ((scrolls != null) && ((scrolls.getScroll() == item) || (scrolls.getSupport() == item))) {
            return true;
        }
        final StoneWindow stones = STONE_WINDOW.get(player);
        return (stones != null) && (stones.getStone() == item);
    }

    /** @return {@code null} when the window is closed */
    public static Item scrollOf(Player player) {
        final ScrollWindow window = SCROLL_WINDOW.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getScroll());
    }

    /** @return {@code null} when no support item is in the window */
    public static Item supportOf(Player player) {
        final ScrollWindow window = SCROLL_WINDOW.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getSupport());
    }

    /** @return {@code null} when the window is closed */
    public static Item stoneOf(Player player) {
        final StoneWindow window = STONE_WINDOW.get(player);
        return window == null ? null : player.getInventory().getItemByObjectId(window.getStone());
    }

    /** The scroll window is open. */
    public static void placeTarget(Player player, long gameMillis) {
        SCROLL_WINDOW.require(player).setTargetPlacedAt(gameMillis);
    }

    /** The scroll window is open. */
    public static void placeSupport(Player player, Item support) {
        SCROLL_WINDOW.require(player).setSupport(support.getObjectId());
    }

    /** The scroll window is open. */
    public static void removeSupport(Player player) {
        SCROLL_WINDOW.require(player).setSupport(0);
    }

    /** Leaves nothing but the scrolls in the window, which has closed by itself when the last one is used up. */
    public static void useAgain(Player player, long gameMillis) {
        final ScrollWindow window = SCROLL_WINDOW.get(player);
        if (window != null) {
            window.setTargetPlacedAt(0);
            window.setSupport(0);
            window.setRestsSince(gameMillis);
        }
    }

    /** The scroll window is open. {@code false} once an enchant has ended in it, or when the scroll was only put in. */
    public static boolean isScrollUsed(Player player) {
        return SCROLL_WINDOW.require(player).getRestsSince() == 0;
    }

    /** The scroll window is open. */
    public static boolean isRested(Player player, long gameMillis) {
        return (gameMillis - SCROLL_WINDOW.require(player).getRestsSince()) >= REST_MILLIS;
    }

    public static void closeScroll(Player player) {
        SCROLL_WINDOW.detach(player);
    }

    /** Closes the window for the client too. */
    public static void cancelScroll(Player player) {
        closeScroll(player);
        player.getPort().emit(MessageShown.of(MessageKey.YOU_HAVE_CANCELLED_THE_ENCHANTING_PROCESS));
        player.getPort().emit(new ScrollEnchantCancelled());
    }

    public static void closeStone(Player player) {
        STONE_WINDOW.detach(player);
    }

    /** The item left the inventory: a window closes without its scroll or stone. */
    @Override
    public void leaves(Player player, Item item) {
        takeOut(player, item.getObjectId());
    }

    public static void takeOut(Player player, int item) {
        final ScrollWindow scrolls = SCROLL_WINDOW.get(player);
        if (scrolls != null) {
            if (scrolls.getScroll() == item) {
                closeScroll(player);
            } else if (scrolls.getSupport() == item) {
                removeSupport(player);
            }
        }
        final StoneWindow stones = STONE_WINDOW.get(player);
        if ((stones != null) && (stones.getStone() == item)) {
            closeStone(player);
        }
    }

    /** The open window of an attribute stone. */
    @Getter
    @RequiredArgsConstructor
    private static final class StoneWindow {
        private final int stone;
    }

    /** The open window of an enchant scroll. */
    @Getter
    @Setter
    @RequiredArgsConstructor
    private static final class ScrollWindow {
        private final int scroll;
        /** 0 while no support item is in. */
        private int support;
        /** Game time the item to enchant was put in, 0 before. */
        private long targetPlacedAt;
        /** Game time since when the scrolls lie here without a use of one, 0 while the use of one stands. */
        private long restsSince;
    }
}
