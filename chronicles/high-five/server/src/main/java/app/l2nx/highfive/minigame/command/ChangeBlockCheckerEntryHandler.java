/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ChangeBlockCheckerEntryHandler implements ContextCommandHandler<Player, ChangeBlockCheckerEntry> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangeBlockCheckerEntry command) {
        final HandysBlockCheckerManager games = HandysBlockCheckerManager.getInstance();
        final int arena = command.arena();
        // Nobody leaves once the game has begun.
        if (!games.isParticipant(player, arena) || games.arenaIsBeingUsed(arena)) {
            return;
        }
        if (command.leaves()) {
            games.removePlayer(player, arena, games.getHolder(arena).getPlayerTeam(player));
        } else if (player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            games.changePlayerToTeam(player, arena);
        } else {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
        }
    }
}
