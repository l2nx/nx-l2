/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanRanks;
import app.l2nx.highfive.clan.view.RankPrivilegesShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ManageRankHandler implements ContextCommandHandler<Player, ManageRank> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ManageRank command) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        if (!command.set()) {
            player.tell(new RankPrivilegesShown(
                    clan.getId(), clan.getRanks().getRights(command.rank()).mask()));
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        if (player.isClanLeader() && ClanRanks.isRank(command.rank())) {
            final ClanPrivileges most =
                    command.rank() == ClanRanks.LAST ? ClanPrivileges.MOST_OF_THE_ACADEMY : ClanPrivileges.ALL;
            clan.getRanks().setRights(command.rank(), command.privileges() & most.mask());
            clan.broadcastClanStatus();
        }
    }
}
