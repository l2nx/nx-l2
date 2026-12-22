/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

/** Where a dead player may get up. */
public enum RestartPoint {
    TOWN,
    CLAN_HALL,
    CASTLE,
    FORTRESS,
    SIEGE_HQ,
    /** Where it lies, for an item or by a right of a game master. */
    IN_PLACE
}
