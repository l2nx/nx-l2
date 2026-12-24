/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class VoteForBlockCheckerHandler implements ContextCommandHandler<Player, VoteForBlockChecker> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, VoteForBlockChecker command) {
        final HandysBlockCheckerManager games = HandysBlockCheckerManager.getInstance();
        if (command.ready() && games.isParticipant(player, command.arena())) {
            games.vote(player, command.arena());
        }
    }
}
