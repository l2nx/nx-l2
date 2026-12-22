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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskJoinPartyRoom;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.request.PlayerRequests;

/**
 * Format: (ch) S
 * @author -Wooden-, Tryskell
 */
public class RequestAskJoinPartyRoom extends ClientPacket {
    private String name;

    @Override
    protected void readImpl() {
        name = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(PartyMatchingRooms.roomOf(player));
        if ((room == null) || (room.getOwner() != player)) {
            player.tell(MessageKey.ONLY_A_ROOM_LEADER_MAY_INVITE_OTHERS_TO_A_PARTY_ROOM);
            return;
        }

        if (room.isFull()) {
            player.tell(MessageKey.THE_PARTY_ROOM_IS_FULL_NO_MORE_CHARACTERS_CAN_BE_INVITED_IN);
            return;
        }

        // Send PartyRoom invite request (with activeChar) name to the target.
        final Player target = World.getPlayer(name);
        if (target != null) {
            if (PlayerRequests.mayAsk(player, target)) {
                player.onTransactionRequest(target, RequestKind.PARTY_MATCHING_ROOM);
                target.sendPacket(new ExAskJoinPartyRoom(player.getName()));
            }
        } else {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
        }
    }
}
