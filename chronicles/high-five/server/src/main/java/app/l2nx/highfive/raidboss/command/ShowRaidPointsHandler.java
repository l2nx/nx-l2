/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.raidboss.view.RaidPointsShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ShowRaidPointsHandler implements ContextCommandHandler<Player, ShowRaidPoints> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowRaidPoints command) {
        if (player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            player.tell(RaidPointsShown.of(player));
        }
    }
}
