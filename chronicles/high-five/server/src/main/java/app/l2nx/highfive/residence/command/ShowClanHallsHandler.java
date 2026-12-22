/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowClanHallsHandler implements ContextCommandHandler<Player, ShowClanHalls> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowClanHalls command) {
        player.tell(new ClanHallsShown(ClanHallTable.getInstance().getAllAuctionableClanHalls().stream()
                .map(ShowClanHallsHandler::row)
                .toList()));
    }

    private static ClanHallsShown.Row row(AuctionableHall hall) {
        final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
        return ClanHallsShown.Row.builder()
                .hallId(hall.getId())
                .owner(owner == null ? null : owner.getName())
                .leader(owner == null ? null : owner.getLeaderName())
                .grade(hall.getGrade())
                .build();
    }
}
