/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.party.PartyWindows;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowCastlesHandler implements ContextCommandHandler<Player, ShowCastles> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowCastles command) {
        player.tell(new CastlesShown(CastleManager.getInstance().getCastles().stream()
                .map(ShowCastlesHandler::row)
                .toList()));
        // TODO: the map needs the places of the party too; tell them where it is opened.
        if (player.isInParty()) {
            player.tell(PartyWindows.positions(player.getParty()));
        }
    }

    private static CastlesShown.Row row(Castle castle) {
        final Clan owner = ClanTable.getInstance().getClan(castle.getOwnerId());
        return CastlesShown.Row.builder()
                .castleId(castle.getResidenceId())
                .owner(owner == null ? null : owner.getName())
                .taxPercent(castle.getTaxPercent())
                .nextSiege(castle.getSiege().getSiegeDate().toInstant())
                .underSiege(castle.getSiege().isInProgress())
                .build();
    }
}
