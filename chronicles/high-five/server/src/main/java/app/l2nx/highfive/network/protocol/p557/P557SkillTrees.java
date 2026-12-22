/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import app.l2nx.highfive.skill.SkillTreeKind;
import org.jspecify.annotations.Nullable;

/** The numbers of the skill trees, which are those of High Five but for one. */
public final class P557SkillTrees {
    private static final int FISHING = 10;

    private P557SkillTrees() {}

    public static int numberOf(SkillTreeKind kind) {
        return kind == SkillTreeKind.FISHING ? FISHING : kind.number();
    }

    /** @return {@code null} for a tree High Five does not have */
    public static @Nullable SkillTreeKind kindOf(int number) {
        if (number == FISHING) {
            return SkillTreeKind.FISHING;
        }

        final SkillTreeKind kind = SkillTreeKind.findByNumber(number);
        return kind == SkillTreeKind.FISHING ? null : kind;
    }
}
