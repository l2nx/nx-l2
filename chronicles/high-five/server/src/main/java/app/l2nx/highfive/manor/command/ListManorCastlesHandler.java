/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.manor.view.ManorCastlesListed.Row;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.session.GameContexts;
import java.util.Comparator;
import org.springframework.stereotype.Component;

@Component
class ListManorCastlesHandler implements ContextCommandHandler<Player, ListManorCastles> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ListManorCastles command) {
        player.getPort()
                .emit(new ManorCastlesListed(CastleManager.getInstance().getCastles().stream()
                        .sorted(Comparator.comparingInt(Castle::getResidenceId))
                        .map(castle -> new Row(castle.getResidenceId(), castle.getName()))
                        .toList()));
    }
}
