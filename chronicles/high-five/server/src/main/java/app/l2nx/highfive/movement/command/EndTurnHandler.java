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
import app.l2nx.highfive.movement.view.TurnEnded;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class EndTurnHandler implements ContextCommandHandler<Player, EndTurn> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EndTurn command) {
        if (Turns.mayTurn(player)) {
            final WorldObject turning = Turns.steeredBy(player);
            if (!Turns.isHeld(player)) {
                turning.setHeading(command.heading() & Turns.CIRCLE);
            }
            // A turn that was seen to begin has to be seen to end, also by a player who is held since.
            Replication.emit(turning, TurnEnded.of(turning));
        }
    }
}
