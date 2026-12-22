/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.actor.Player;

/** Lets a slice that knows the stores, a duel for example, stand in the way of one: the stores cannot ask it themselves. */
public interface StoreObstacle {
    /** The player is told that nobody runs a store while fighting. */
    boolean isFighting(Player owner);
}
