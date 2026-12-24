/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

public enum StateChange {
    /** HP, MP and CP. */
    STATUS(ReplicationLane.FEW),
    /** The last event on where a player or its summon walks or stands, for its viewers. */
    MOVEMENT(ReplicationLane.MOVEMENT),
    /** Whom a player has selected, for its viewers. */
    TARGET(ReplicationLane.MOVEMENT),
    /** Attack and cast speed, for its viewers; {@link #APPEARANCE} covers it. */
    SPEED(ReplicationLane.VIEWERS),
    APPEARANCE(ReplicationLane.VIEWERS),
    /** What a player is to each of its viewers: who may attack it, whose ally it is. {@link #RELATIONS} is the other way round. */
    RELATION_TO_VIEWERS(ReplicationLane.VIEWERS),
    /** A player's own full state, for the player alone. */
    OWN_STATE(ReplicationLane.FEW),
    /** What the player has in the inventory, or the pet in its bag, for the player alone. */
    INVENTORY(ReplicationLane.FEW),
    /** Effect icons, for the player and its party. */
    EFFECTS(ReplicationLane.FEW),
    /** Effect icons, for the party alone; {@link #EFFECTS} covers it. */
    PARTY_EFFECTS(ReplicationLane.FEW),
    /** What the players in its view are to the player: who may be attacked, who is an ally. */
    RELATIONS(ReplicationLane.RELATIONS);

    private final ReplicationLane lane;

    StateChange(ReplicationLane lane) {
        this.lane = lane;
    }

    public ReplicationLane lane() {
        return lane;
    }
}
