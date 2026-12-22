/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ListCursedWeaponsHandler implements ContextCommandHandler<Player, ListCursedWeapons> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ListCursedWeapons command) {
        player.tell(new CursedWeaponsListed(
                List.copyOf(CursedWeaponsManager.getInstance().getCursedWeaponsIds())));
    }
}
