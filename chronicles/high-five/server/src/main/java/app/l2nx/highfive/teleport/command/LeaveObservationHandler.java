/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.teleport.Observations;
import org.springframework.stereotype.Component;

@Component
class LeaveObservationHandler implements ContextCommandHandler<Player, LeaveObservation> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LeaveObservation command) {
        // A viewer of the Olympiad leaves by a command of its own, which also takes them out of the arena.
        if (Observers.isObserver(player) && (OlympiadMatches.idOf(player) < 0)) {
            Observations.end(player);
        }
    }
}
