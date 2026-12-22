/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import lombok.Builder;

/**
 * @param position counted over the pages of the bar, {@link ShownShortcut#SLOTS_ON_PAGE} to a page
 * @param id of a skill, an action, a macro, a recipe or a bookmark; the handle of an item
 * @param level of a skill
 * @param ofSummon whether the summon acts; it is not stored
 */
@Builder(toBuilder = true)
public record Shortcut(int position, ShortcutType type, int id, int level, boolean ofSummon) {
    boolean leadsTo(ShortcutType otherType, int otherId) {
        return (type == otherType) && (id == otherId);
    }
}
