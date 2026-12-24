/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

/** What counts for the badges after a territory war. */
public enum WarPoint {
    PLAYER_KILL,
    QUEST,
    NPC_KILL,
    CATAPULT_KILL,
    /** An enemy ward brought home. */
    WARD,
    MINUTE_IN_THE_GAME
}
