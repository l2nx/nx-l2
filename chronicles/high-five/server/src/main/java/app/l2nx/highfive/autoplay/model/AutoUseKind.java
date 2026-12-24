/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.model;

/** What the server uses for a player by itself. */
public enum AutoUseKind {
    ACTION,
    BUFF,
    SKILL,
    SUPPLY_ITEM,
    /** Drunk when the HP is low; one at most. */
    POTION_ITEM
}
