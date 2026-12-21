/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.chat.Snooping;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class StopSnoopingHandler implements ContextCommandHandler<Player, StopSnooping> {
    private final Snooping snooping;

    StopSnoopingHandler(Snooping snooping) {
        this.snooping = snooping;
    }

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player snooper, StopSnooping command) {
        final Player snooped = World.getPlayer(command.playerHandle());
        if (snooped != null) {
            snooping.stop(snooper, snooped);
        }
    }
}
