/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceivePowerInfo;
import app.l2nx.highfive.util.PacketLimit;

/**
 * Format: (ch) Sd
 * @author -Wooden-
 */
public class RequestPledgeSetMemberPowerGrade extends ClientPacket {
    private String member;
    private int powerGrade;

    @Override
    protected void readImpl() {
        member = readString();
        powerGrade = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // The change resends the member list to the whole clan.
        if (!getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }

        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }

        if (!player.hasAccess(ClanAccess.MODIFY_RANKS) || !Clan.isPowerGrade(powerGrade)) {
            return;
        }

        final ClanMember member = clan.getClanMember(this.member);
        if (member == null) {
            return;
        }

        if (member.getObjectId() == clan.getLeaderId()) {
            return;
        }

        if (member.getPledgeType() == Clan.SUBUNIT_ACADEMY) {
            // Also checked from client side.
            player.tell(ServerText.CANNOT_CHANGE_ACADEMY_GRADE);
            return;
        }

        // Nobody raises a member, themselves included, above their own rights, or moves one who has more than they do.
        final ClanPrivileges own = ClanMemberships.privilegesOf(player);
        if (!own.includes(clan.getRankPrivs(powerGrade)) || !own.includes(member.getPrivileges())) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }

        member.setPowerGrade(powerGrade);

        final Player memberPlayer = member.getPlayer();
        if (memberPlayer != null) {
            memberPlayer.updateUserInfo();
        }

        // First: the window of the clan may wait its turn, and would close this one.
        player.sendPacket(new PledgeReceivePowerInfo(member));
        clan.broadcastClanStatus();
    }
}
