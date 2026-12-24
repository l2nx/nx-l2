/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class EndMovieHandler implements ContextCommandHandler<Player, EndMovie> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EndMovie command) {
        if ((player.getMovieHolder() == null) || !player.getMovieHolder().isShowing(command.movie())) {
            return;
        }
        player.stopMovie();
        // Still in the world for everybody who asks, while the client gets it anew.
        player.setTeleporting(true, false);
        player.decayMe();
        player.spawnMe(player.getX(), player.getY(), player.getZ());
        player.setTeleporting(false, false);
    }
}
