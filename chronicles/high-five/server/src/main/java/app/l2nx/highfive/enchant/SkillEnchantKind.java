/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import org.jspecify.annotations.Nullable;

/** What a player can have done to the enchant of a skill. The clients name it by its place here. */
public enum SkillEnchantKind {
    /** One step on; a failure takes every enchant away. */
    NORMAL,
    /** One step on for a higher price; a failure changes nothing. */
    SAFE,
    /** One step back. */
    UNTRAIN,
    /** The same step of another route, or a lower one. */
    ROUTE_CHANGE;

    private static final SkillEnchantKind[] BY_NUMBER = values();

    /** @return {@code null} for a kind High Five does not have */
    public static @Nullable SkillEnchantKind of(int number) {
        return (number >= 0) && (number < BY_NUMBER.length) ? BY_NUMBER[number] : null;
    }
}
