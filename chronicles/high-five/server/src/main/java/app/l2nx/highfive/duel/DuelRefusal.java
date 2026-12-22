/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

/** Why a player cannot be challenged to a duel. */
public enum DuelRefusal {
    IN_BATTLE,
    HP_OR_MP_BELOW_HALF,
    ALREADY_IN_A_DUEL,
    IN_THE_OLYMPIAD,
    HOLDS_A_CURSED_WEAPON,
    IN_A_PRIVATE_STORE,
    RIDING,
    FISHING,
    PROHIBITED_AREA
}
