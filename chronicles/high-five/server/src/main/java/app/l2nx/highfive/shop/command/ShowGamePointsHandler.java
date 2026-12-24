/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.view.GamePointsShown;
import org.springframework.stereotype.Component;

@Component
class ShowGamePointsHandler implements ContextCommandHandler<Player, ShowGamePoints> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowGamePoints command) {
        player.tell(GamePointsShown.of(player));
    }
}
