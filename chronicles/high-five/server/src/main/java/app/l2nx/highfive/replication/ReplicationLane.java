/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

/** The queue of a change, by who gets it. A pass serves them in this order, so a crowd's appearances never delay anybody's own HP. */
public enum ReplicationLane {
    /** A handful: the player itself, its party, whoever targets the creature. */
    FEW,
    /** Everybody whose client has the creature, in a queue of its own: a small event must not wait behind the looks. */
    MOVEMENT,
    /** Everybody whose client has the creature: thousands in a siege. */
    VIEWERS,
    /** The player alone, with an answer for everybody it sees: thousands of answers for each player of a siege. */
    RELATIONS
}
