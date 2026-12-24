/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.SiegeWindows;
import org.springframework.stereotype.Component;

@Component
class ShowFortressSiegesHandler implements ContextCommandHandler<Player, ShowFortressSieges> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowFortressSieges command) {
        for (Fort fortress : FortManager.getInstance().getForts()) {
            if (fortress.getSiege().isInProgress()) {
                player.tell(SiegeWindows.of(fortress));
            }
        }
    }
}
