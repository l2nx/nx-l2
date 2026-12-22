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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;

/**
 * Format: (ch) dSS
 * @author -Wooden-
 */
public class RequestPledgeSetAcademyMaster extends ClientPacket {
    private String currPlayerName;
    private int set; // 1 set, 0 delete
    private String targetPlayerName;

    @Override
    protected void readImpl() {
        set = readInt();
        currPlayerName = readString();
        targetPlayerName = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }

        if (!player.hasAccess(ClanAccess.DISMISS_MENTEE)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_DISMISS_AN_APPRENTICE);
            return;
        }

        final ClanMember currentMember = clan.getClanMember(currPlayerName);
        final ClanMember targetMember = clan.getClanMember(targetPlayerName);
        if ((currentMember == null) || (targetMember == null)) {
            return;
        }

        ClanMember apprenticeMember;
        ClanMember sponsorMember;
        if (currentMember.getPledgeType() == Clan.SUBUNIT_ACADEMY) {
            apprenticeMember = currentMember;
            sponsorMember = targetMember;
        } else {
            apprenticeMember = targetMember;
            sponsorMember = currentMember;
        }

        final Player apprentice = apprenticeMember.getPlayer();
        final Player sponsor = sponsorMember.getPlayer();
        MessageShownBuilder sm = null;
        if (set == 0) {
            apprenticeMember.setApprenticeAndSponsor(0, 0);
            sponsorMember.setApprenticeAndSponsor(0, 0);
            sm = MessageShown.builder(MessageKey.S2_CLAN_MEMBER_C1_S_APPRENTICE_HAS_BEEN_REMOVED);
        } else {
            if ((apprenticeMember.getSponsor() != 0)
                    || (sponsorMember.getApprentice() != 0)
                    || (apprenticeMember.getApprentice() != 0)
                    || (sponsorMember.getSponsor() != 0)) {
                // TODO retail message
                player.tell(ServerText.REMOVE_CONNECTIONS_FIRST);
                return;
            }

            apprenticeMember.setApprenticeAndSponsor(0, sponsorMember.getObjectId());
            sponsorMember.setApprenticeAndSponsor(apprenticeMember.getObjectId(), 0);
            sm = MessageShown.builder(MessageKey.S2_HAS_BEEN_DESIGNATED_AS_THE_APPRENTICE_OF_CLAN_MEMBER_S1);
        }

        sm.text(sponsorMember.getName());
        sm.text(apprenticeMember.getName());
        if ((sponsor != player) && (sponsor != apprentice)) {
            player.tell(sm.build());
        }

        if (sponsor != null) {
            sponsor.tell(sm.build());
        }

        if (apprentice != null) {
            apprentice.tell(sm.build());
        }
    }
}
