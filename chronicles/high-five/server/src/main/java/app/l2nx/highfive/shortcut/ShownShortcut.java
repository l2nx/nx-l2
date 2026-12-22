/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import lombok.Builder;

/**
 * @param position counted over all pages
 * @param id of what it stands for: the handle of an item, otherwise its id
 * @param level of a skill
 * @param reuseGroup the cooldown an item shares, {@code null} for none
 * @param ofSummon it acts for the summon and not for the player
 */
@Builder(toBuilder = true)
public record ShownShortcut(int position, ShortcutType type, int id, int level, Integer reuseGroup, boolean ofSummon) {
    public static final int SLOTS_ON_PAGE = 12;
    public static final int OF_PLAYER = 1;
    public static final int OF_SUMMON = 2;

    private static final int PAGES = 11;

    public static boolean isOnAPage(int position) {
        return (position >= 0) && (position < (PAGES * SLOTS_ON_PAGE));
    }

    public static ShownShortcut of(Player player, Shortcut shortcut) {
        return builder()
                .position(shortcut.position())
                .type(shortcut.type())
                .id(shortcut.id())
                .level(shortcut.level())
                .reuseGroup(shortcut.type() == ShortcutType.ITEM ? reuseGroupOf(player, shortcut.id()) : null)
                .ofSummon(shortcut.ofSummon())
                .build();
    }

    private static Integer reuseGroupOf(Player player, int itemHandle) {
        final Item item = player.getInventory().getItemIncludingPending(itemHandle);
        return (item == null) || (item.getSharedReuseGroup() < 0) ? null : item.getSharedReuseGroup();
    }
}
