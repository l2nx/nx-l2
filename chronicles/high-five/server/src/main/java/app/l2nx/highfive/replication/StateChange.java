/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

public enum StateChange {
    /** HP, MP and CP. */
    STATUS,
    /** Attack and cast speed, for its viewers; {@link #APPEARANCE} covers it. */
    SPEED,
    APPEARANCE,
    /** A player's own full state, for the player alone. */
    OWN_STATE,
    /** Effect icons, for the player and its party. */
    EFFECTS,
    /** Effect icons, for the party alone; {@link #EFFECTS} covers it. */
    PARTY_EFFECTS
}
