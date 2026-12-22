/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.clan.view.WarsShown.War;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.session.GameContexts;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.springframework.stereotype.Component;

@Component
class ShowWarsHandler implements ContextCommandHandler<Player, ShowWars> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowWars command) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        final IntArrayList handles = new IntArrayList();
        if (command.against()) {
            clan.collectAttackerList(handles);
        } else {
            clan.collectWarList(handles);
        }
        player.tell(new WarsShown(
                command.against(),
                handles.intStream()
                        .mapToObj(ClanTable.getInstance()::getClan)
                        .map(enemy -> new War(enemy.getName(), clan.isAtWarWith(enemy) && enemy.isAtWarWith(clan)))
                        .toList()));
    }
}
