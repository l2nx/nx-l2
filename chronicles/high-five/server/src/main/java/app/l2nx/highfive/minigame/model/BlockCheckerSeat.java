/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The arena of Handy's Block Checker a player plays in, from the start of the match to its end. */
public record BlockCheckerSeat(int arena) {
    public static final ComponentKey<BlockCheckerSeat> KEY = ComponentKey.of(BlockCheckerSeat.class);
}
