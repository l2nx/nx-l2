/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class SurrenderDuelHandler implements ContextCommandHandler<Player, SurrenderDuel> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SurrenderDuel command) {
        DuelManager.getInstance().doSurrender(player);
    }
}
