/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.mechanics.stats;

/** {@code base} already includes the template or transformation value and the {@code BASE} modifiers. */
public final class DerivedStats {
    private DerivedStats() {}

    public static double maxHp(double base, double conBonus) {
        return base * conBonus;
    }

    public static double maxCp(double base, double conBonus) {
        return base * conBonus;
    }

    public static double maxMp(double base, double menBonus) {
        return base * menBonus;
    }

    public static double pAtk(double base, double strBonus, double levelMod) {
        return base * strBonus * levelMod;
    }

    public static double mAtk(double base, double intBonus, double levelMod) {
        return base * (intBonus * intBonus) * (levelMod * levelMod);
    }

    public static double pDef(double base, double levelMod) {
        return base * levelMod;
    }

    public static double mDef(double base, double menBonus, double levelMod) {
        return base * menBonus * levelMod;
    }

    public static double pAtkSpd(double base, double dexBonus) {
        return base * dexBonus;
    }

    public static double mAtkSpd(double base, double witBonus) {
        return base * witBonus;
    }

    public static double moveSpeed(double base, double dexBonus) {
        return base * dexBonus;
    }

    /** Out of 1,000. */
    public static double criticalRate(double base, double dexBonus) {
        return base * dexBonus * 10;
    }

    /** Out of 1,000. */
    public static double magicCriticalRate(double base, double witBonus) {
        return base * witBonus * 10;
    }

    public static double accuracy(double base, int dex, int level) {
        double value = base + (Math.sqrt(dex) * 6) + level;
        if (level > 77) {
            value += level - 76;
        }
        if (level > 69) {
            value += level - 69;
        }

        return value;
    }

    public static double playerEvasion(double base, int dex, int level) {
        final double value = base + (Math.sqrt(dex) * 6) + level;
        if (level < 70) {
            return value;
        }

        return value + ((level - 69) * (level >= 78 ? 1.2 : 1));
    }

    public static double evasion(double base, int dex, int level) {
        final double value = base + (Math.sqrt(dex) * 6) + level;
        return level > 69 ? value + (level - 69) + 2 : value;
    }
}
