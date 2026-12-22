/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block;

import app.l2nx.highfive.entity.actor.Player;

/** Lets the slice that knows the friends stand in the way of a block: the block list cannot ask it itself. */
public interface BlockObstacle {
    /** The player is told that this one is a friend. */
    boolean isFriend(Player player, int handle);
}
