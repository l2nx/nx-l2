/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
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

    public static ShownShortcut of(Shortcut shortcut) {
        return builder()
                .position((shortcut.getPage() * SLOTS_ON_PAGE) + shortcut.getSlot())
                .type(shortcut.getType())
                .id(shortcut.getId())
                .level(shortcut.getLevel())
                .reuseGroup(shortcut.getSharedReuseGroup() < 0 ? null : shortcut.getSharedReuseGroup())
                .ofSummon(shortcut.getCharacterType() == OF_SUMMON)
                .build();
    }
}
