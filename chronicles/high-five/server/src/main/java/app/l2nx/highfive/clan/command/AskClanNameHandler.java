/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.view.ClanNamed;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AskClanNameHandler implements ContextCommandHandler<Player, AskClanName> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AskClanName command) {
        final Clan clan = ClanTable.getInstance().getClan(command.clanHandle());
        if (clan != null) {
            player.tell(new ClanNamed(clan.getId(), clan.getName(), clan.getAllyName()));
        }
    }
}
