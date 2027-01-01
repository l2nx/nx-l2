/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.ReadyAsked;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.StartsIn;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Teams;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** A player on a waiting list of Handy's Block Checker is not playing yet: {@link #isPlaying} is false for them. */
@Component
public class BlockChecker implements PlayerLifecycle {
    private static final ComponentKey<BlockCheckerSeat> BLOCK_CHECKER_SEAT = ComponentKey.of(BlockCheckerSeat.class);
    private static final int MOST_PLAYERS = 12;
    private static final int SECONDS_TO_GET_READY = 10;

    /** Replaces the waiting lists of all arenas with empty ones: only at the start of the server. */
    public void openArenas() {
        HandysBlockCheckerManager.getInstance().startUpParticipantsQueue();
    }

    public void register(Player player, int arena) {
        final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
        final ArenaParticipantsHolder waiting = arenas.getHolder(arena);
        if (waiting.getAllPlayers().size() == MOST_PLAYERS) {
            player.tell(MessageKey.YOU_CANNOT_REGISTER_BECAUSE_CAPACITY_HAS_BEEN_EXCEEDED);
            return;
        }

        if (arenas.arenaIsBeingUsed(arena)) {
            player.tell(MessageKey.THE_MATCH_IS_BEING_PREPARED_PLEASE_TRY_AGAIN_LATER);
            return;
        }

        if (!arenas.addPlayerToArena(player, arena)) {
            return;
        }

        player.tell(Teams.of(arena, waiting.getBluePlayers(), waiting.getRedPlayers()));
        final int minTeam = GameSettings.BLOCK_CHECKER.get().minTeam();
        if ((waiting.getBlueTeamSize() >= minTeam) && (waiting.getRedTeamSize() >= minTeam)) {
            waiting.updateEvent();
            waiting.tell(ReadyAsked.INSTANCE);
            waiting.tell(new StartsIn(SECONDS_TO_GET_READY));
        }
    }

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

    /** Who plays already stays in the match until it ends. */
    @EventListener
    void on(OfflineTradeStarted started) {
        if (!isPlaying(started.player())) {
            HandysBlockCheckerManager.getInstance().stopWaiting(started.player());
        }
    }

    @Override
    public void leaving(Player player) {
        final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
        if (isPlaying(player)) {
            arenas.onDisconnect(player);
        } else {
            arenas.stopWaiting(player);
        }
    }

    private record BlockCheckerSeat(int arena) {}
}
