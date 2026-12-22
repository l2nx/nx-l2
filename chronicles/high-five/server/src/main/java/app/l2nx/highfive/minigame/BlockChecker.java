/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.model.BlockCheckerSeat;

/** Who plays Handy's Block Checker. Waiting for a match is not playing. */
public final class BlockChecker {
    private BlockChecker() {}

    public static void enter(Player player, int arena) {
        BlockCheckerSeat.KEY.attach(player, new BlockCheckerSeat(arena));
    }

    public static void leave(Player player) {
        BlockCheckerSeat.KEY.detach(player);
    }

    public static boolean isPlaying(Player player) {
        return BlockCheckerSeat.KEY.get(player) != null;
    }

    /** The player is playing. */
    public static int arenaOf(Player player) {
        return BlockCheckerSeat.KEY.get(player).arena();
    }
}
