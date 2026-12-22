/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ExchangeMembersHandler implements ContextCommandHandler<Player, ExchangeMembers> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ExchangeMembers command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final Clan clan = player.getClan();
        final ClanMember member = clan == null ? null : clan.getClanMember(command.memberName());
        final ClanMember other = clan == null ? null : clan.getClanMember(command.otherName());
        if ((member == null)
                || (other == null)
                || staysInTheMainUnit(clan, member)
                || staysInTheMainUnit(clan, other)) {
            return;
        }
        // The two change places, so no unit grows; the academy is joined and left by its own rules.
        final int from = member.getPledgeType();
        final int to = command.subunit();
        if ((from == to)
                || (other.getPledgeType() != to)
                || (from == Clan.SUBUNIT_ACADEMY)
                || (to == Clan.SUBUNIT_ACADEMY)) {
            return;
        }
        if (!player.hasAccess(ClanAccess.MODIFY_RANKS)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        member.setPledgeType(to);
        other.setPledgeType(from);
        clan.broadcastClanStatus();
    }

    /** The leader of the clan and those of its subunits, who are named from the main unit. */
    private static boolean staysInTheMainUnit(Clan clan, ClanMember member) {
        return (member.getObjectId() == clan.getLeaderId()) || (clan.getLeaderSubPledge(member.getObjectId()) != 0);
    }
}
