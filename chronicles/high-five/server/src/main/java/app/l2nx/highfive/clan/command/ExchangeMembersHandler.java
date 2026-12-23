/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanMemberPairs;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ExchangeMembersHandler implements ContextCommandHandler<Player, ExchangeMembers> {
    private final ClanMemberPairs pairs;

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
        if ((member == null) || (other == null) || !mayExchange(player, clan, member, other, command.subunit())) {
            return;
        }
        pairs.change(member, other, () -> {
            if (!mayExchange(player, clan, member, other, command.subunit())) {
                return false;
            }
            other.setPledgeType(member.getPledgeType());
            member.setPledgeType(command.subunit());
            ClanSkillGrants.refresh(member);
            ClanSkillGrants.refresh(other);
            clan.broadcastClanStatus();
            return true;
        });
    }

    /** Asked again when the two can be stored: any of the three may have left, or lost the right, or changed places. */
    private static boolean mayExchange(Player player, Clan clan, ClanMember member, ClanMember other, int to) {
        if ((player.getClan() != clan)
                || (clan.getClanMember(member.getObjectId()) != member)
                || (clan.getClanMember(other.getObjectId()) != other)
                || staysInTheMainUnit(clan, member)
                || staysInTheMainUnit(clan, other)) {
            return false;
        }
        // The two change places, so no unit grows; the academy is joined and left by its own rules.
        final int from = member.getPledgeType();
        if ((from == to)
                || (other.getPledgeType() != to)
                || (from == Clan.SUBUNIT_ACADEMY)
                || (to == Clan.SUBUNIT_ACADEMY)) {
            return false;
        }
        if (!player.hasAccess(ClanAccess.MODIFY_RANKS)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }
        return true;
    }

    /** The leader of the clan and those of its subunits, who are named from the main unit. */
    private static boolean staysInTheMainUnit(Clan clan, ClanMember member) {
        return (member.getObjectId() == clan.getLeaderId())
                || (clan.getSubunits().getLedBy(member.getObjectId()) != 0);
    }
}
