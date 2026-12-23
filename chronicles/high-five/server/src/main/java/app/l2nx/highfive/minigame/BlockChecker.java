/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import org.springframework.stereotype.Component;

/** Who plays Handy's Block Checker. Waiting for a match is not playing. */
@Component
public class BlockChecker implements PlayerLifecycle {
    private static final ComponentKey<BlockCheckerSeat> BLOCK_CHECKER_SEAT = ComponentKey.of(BlockCheckerSeat.class);

    public static void enter(Player player, int arena) {
        BLOCK_CHECKER_SEAT.attach(player, new BlockCheckerSeat(arena));
    }

    public static void leave(Player player) {
        BLOCK_CHECKER_SEAT.detach(player);
    }

    public static boolean isPlaying(Player player) {
        return BLOCK_CHECKER_SEAT.get(player) != null;
    }

    /** The player is playing. */
    public static int arenaOf(Player player) {
        return BLOCK_CHECKER_SEAT.require(player).arena();
    }

    @Override
    public void leaving(Player player) {
        if (isPlaying(player)) {
            HandysBlockCheckerManager.getInstance().onDisconnect(player);
        }
    }

    /** The arena of Handy's Block Checker a player plays in, from the start of the match to its end. */
    private record BlockCheckerSeat(int arena) {}
}
