/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.movement.Turns;
import app.l2nx.highfive.movement.view.TurnStarted;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class StartTurnHandler implements ContextCommandHandler<Player, StartTurn> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, StartTurn command) {
        if (Turns.mayTurn(player) && !Turns.isHeld(player)) {
            final WorldObject turning = Turns.steeredBy(player);
            Replication.emit(
                    turning, TurnStarted.of(turning, command.heading() & Turns.CIRCLE, Integer.signum(command.side())));
        }
    }
}
