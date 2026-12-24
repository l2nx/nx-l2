/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.territory.view.TerritoriesShown;
import app.l2nx.highfive.territory.view.TerritoryWardsShown;
import org.springframework.stereotype.Component;

@Component
class ShowTerritoriesHandler implements ContextCommandHandler<Player, ShowTerritories> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowTerritories command) {
        player.tell(TerritoriesShown.now());
        player.tell(TerritoryWardsShown.now());
    }
}
