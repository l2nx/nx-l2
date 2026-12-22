/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.entity.item.type.WeaponType;

/** S80 and S84 grades must be passed as S: see {@code ItemTemplate#getCrystalTypePlus()}. */
public final class EnchantBonus {
    private static final int SAFE_LEVEL = 3;

    private EnchantBonus() {}

    public static int defence(int enchant) {
        return safe(enchant) + (3 * over(enchant));
    }

    public static int magicAttack(CrystalType grade, int enchant) {
        final int step = switch (grade) {
            case S -> 4;
            case A, B, C -> 3;
            default -> 2;
        };

        return step * (safe(enchant) + (2 * over(enchant)));
    }

    public static int physicalAttack(CrystalType grade, WeaponType type, boolean twoHanded, int enchant) {
        return physicalStep(grade, type, twoHanded) * (safe(enchant) + (2 * over(enchant)));
    }

    private static int physicalStep(CrystalType grade, WeaponType type, boolean twoHanded) {
        final int oneHanded = switch (grade) {
            case S -> 5;
            case A -> 4;
            case B, C -> 3;
            default -> 2;
        };
        final boolean graded = oneHanded > 2;
        if (graded && !twoHanded) {
            return oneHanded;
        }

        return switch (type) {
            case BOW -> graded ? 2 * oneHanded : 4;
            case CROSSBOW -> oneHanded + (graded ? 2 : 1);
            default -> oneHanded + (graded ? 1 : 0);
        };
    }

    private static int safe(int enchant) {
        return Math.clamp(enchant, 0, SAFE_LEVEL);
    }

    private static int over(int enchant) {
        return Math.max(0, enchant - SAFE_LEVEL);
    }
}
