/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

/** Why a player has to stay in the world for now, as the log says it. */
public enum LeaveRefusal {
    STILL_ENTERS,
    TRADES,
    CHANGES_CLASS,
    IN_COMBAT,
    ON_EVENT,
    IN_FESTIVAL
}
