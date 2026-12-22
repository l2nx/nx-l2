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
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.party.PartyRoomInvitation;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;

/**
 * Format: (ch) d
 * @author -Wooden-, Tryskell
 */
public class AnswerJoinPartyRoom extends ClientPacket {
    private int answer; // 1 or 0

    @Override
    protected void readImpl() {
        answer = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final ReceivedRequest<PartyRoomInvitation> received =
                PlayerRequests.take(player, PartyRoomInvitation.class, answer == 1);
        if (received == null) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
            return;
        }

        final Player partner = received.from();

        // If answer is positive, join the requester's PartyRoom.
        if (answer == 1) {
            final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(PartyMatchingRooms.roomOf(partner));
            if ((room == null) || (room.getOwner() != partner)) {
                player.tell(ServerText.INVITATION_NO_LONGER_VALID);
                return;
            }

            RequestPartyMatchDetail.enter(player, room);
        } else {
            partner.tell(MessageKey.THE_RECIPIENT_OF_YOUR_INVITATION_DID_NOT_ACCEPT_THE_PARTY_MATCHING_INVITATION);
        }
    }
}
