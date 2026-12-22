/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** For the owner alone. */
public interface CombatStatsView {
    int strength();

    int dexterity();

    int constitution();

    int intelligence();

    int wit();

    int mentality();

    double physicalAttack();

    double magicAttack();

    double physicalDefence();

    double magicDefence();

    int evasion();

    int accuracy();

    int criticalRate();

    int magicCriticalRate();

    /** An element of {@code Elementals}, {@code null} without one. */
    Byte attackElement();

    int attackElementPower();

    int elementDefence(byte element);
}
