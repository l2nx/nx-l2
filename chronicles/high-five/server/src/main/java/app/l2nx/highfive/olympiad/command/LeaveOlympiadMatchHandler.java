/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Spectators;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class LeaveOlympiadMatchHandler implements ContextCommandHandler<Player, LeaveOlympiadMatch> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LeaveOlympiadMatch command) {
        if (Observers.isObserver(player)) {
            Spectators.leave(player);
        }
    }
}
