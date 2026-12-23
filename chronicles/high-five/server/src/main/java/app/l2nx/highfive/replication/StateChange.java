/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

public enum StateChange {
    /** HP, MP and CP. */
    STATUS(Receivers.FEW),
    /** Attack and cast speed, for its viewers; {@link #APPEARANCE} covers it. */
    SPEED(Receivers.VIEWERS),
    APPEARANCE(Receivers.VIEWERS),
    /** A player's own full state, for the player alone. */
    OWN_STATE(Receivers.FEW),
    /** What the player has in the inventory, or the pet in its bag, for the player alone. */
    INVENTORY(Receivers.FEW),
    /** Effect icons, for the player and its party. */
    EFFECTS(Receivers.FEW),
    /** Effect icons, for the party alone; {@link #EFFECTS} covers it. */
    PARTY_EFFECTS(Receivers.FEW),
    /** What the players in its view are to the player: who may be attacked, who is an ally. */
    RELATIONS(Receivers.RELATIONS);

    private final Receivers receivers;

    StateChange(Receivers receivers) {
        this.receivers = receivers;
    }

    public Receivers receivers() {
        return receivers;
    }
}
