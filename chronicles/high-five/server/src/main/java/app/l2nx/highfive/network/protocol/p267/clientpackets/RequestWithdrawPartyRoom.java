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
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExClosePartyRoom;
import app.l2nx.highfive.party.PartyMatchingRooms;

/**
 * @author Gnacik
 */
public class RequestWithdrawPartyRoom extends ClientPacket {
    private int roomid;

    @SuppressWarnings("unused")
    private int unk1;

    @Override
    protected void readImpl() {
        roomid = readInt();
        unk1 = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(roomid);
        if ((room == null) || !room.containsMember(player)) {
            return;
        }

        if ((player.isInParty() && room.getOwner().isInParty())
                && (player.getParty().getLeaderObjectId()
                        == room.getOwner().getParty().getLeaderObjectId())) {
            // If user is in party with Room Owner
            // is not removed from Room

            // _activeChar.setPartyMatching(0);
            player.broadcastUserInfo();
        } else {
            room.deleteMember(player);

            PartyMatchingRooms.leave(player);
            // _activeChar.setPartyMatching(0);
            player.sendPacket(new ExClosePartyRoom());
            player.sendPacket(SystemMessageId.YOU_HAVE_EXITED_THE_PARTY_ROOM);
        }
    }
}
