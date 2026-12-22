/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

/** Stored by its position. */
public enum BossStatus {
    ALIVE,
    /** Players are in, the boss comes soon. */
    WAITING,
    IN_FIGHT,
    DEAD
}
