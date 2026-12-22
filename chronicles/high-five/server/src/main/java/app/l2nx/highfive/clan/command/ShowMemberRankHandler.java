/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.view.MemberRankShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowMemberRankHandler implements ContextCommandHandler<Player, ShowMemberRank> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowMemberRank command) {
        final Clan clan = player.getClan();
        final ClanMember member = clan == null ? null : clan.getClanMember(command.memberName());
        if (member != null) {
            player.tell(viewOf(member));
        }
    }

    static MemberRankShown viewOf(ClanMember member) {
        final int rank = member.getPowerGrade();
        return new MemberRankShown(
                member.getName(),
                rank,
                member.getClan().getRanks().getRights(rank).mask());
    }
}
