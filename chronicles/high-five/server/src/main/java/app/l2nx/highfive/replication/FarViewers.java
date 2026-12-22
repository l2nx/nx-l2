/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

/** What the viewers of a player get of an event when a crowd sees that player and they do not see it whole. */
public enum FarViewers {
    AT_ONCE,
    /** The latest state, once they begin to see the player whole. */
    LATER,
    NEVER
}
