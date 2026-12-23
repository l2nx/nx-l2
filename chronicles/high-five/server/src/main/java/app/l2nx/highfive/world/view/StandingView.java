/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** What others think of a character. */
public interface StandingView {
    int pvpFlag();

    int karma();

    boolean noblesse();

    /** With the aura of a hero, which a game master may have too. */
    boolean hero();

    int recommendations();

    /** {@code null} without a cursed weapon. */
    Integer cursedWeaponLevel();

    /** {@code null} when it takes no part in a siege or a territory war. */
    SiegeSide siegeSide();

    enum SiegeSide {
        ATTACKER,
        DEFENDER,
        /** The attacker of a territory war. */
        TERRITORY_ATTACKER;

        public boolean attacks() {
            return this != DEFENDER;
        }
    }
}
