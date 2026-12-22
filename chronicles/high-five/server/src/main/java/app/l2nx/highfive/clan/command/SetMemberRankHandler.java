/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clan.ClanRanks;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class SetMemberRankHandler implements ContextCommandHandler<Player, SetMemberRank> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SetMemberRank command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final Clan clan = player.getClan();
        final ClanMember member = clan == null ? null : clan.getClanMember(command.memberName());
        if ((member == null) || (member.getObjectId() == clan.getLeaderId()) || !ClanRanks.isRank(command.rank())) {
            return;
        }
        if (member.getPledgeType() == Clan.SUBUNIT_ACADEMY) {
            player.tell(ServerText.CANNOT_CHANGE_ACADEMY_GRADE);
            return;
        }
        // Nobody raises a member, themselves included, above their own rights, or moves one who has more than they do.
        final ClanPrivileges own = ClanMemberships.privilegesOf(player);
        if (!player.hasAccess(ClanAccess.MODIFY_RANKS)
                || !own.includes(clan.getRanks().getRights(command.rank()))
                || !own.includes(member.getPrivileges())) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        member.setPowerGrade(command.rank());
        // First: the window of the clan may wait its turn, and would close this one.
        player.tell(ShowMemberRankHandler.viewOf(member));
        clan.broadcastClanStatus();
    }
}
