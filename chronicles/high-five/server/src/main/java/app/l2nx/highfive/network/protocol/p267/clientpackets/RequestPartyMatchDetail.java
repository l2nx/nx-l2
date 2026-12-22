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
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExManagePartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartyMatchDetail;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.party.PartyMatchingRooms.RoomRefusal;

/**
 * @author Gnacik
 */
public class RequestPartyMatchDetail extends ClientPacket {
    private int roomid;

    @SuppressWarnings("unused")
    private int unk1;

    @SuppressWarnings("unused")
    private int unk2;

    @SuppressWarnings("unused")
    private int unk3;

    @Override
    protected void readImpl() {
        roomid = readInt();

        // If player click on Room all unk are 0
        // If player click AutoJoin values are -1 1 1
        unk1 = readInt();
        unk2 = readInt();
        unk3 = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(roomid);
        if (room != null) {
            enter(player, room);
        }
    }

    /** The player enters by their own choice, from the list of rooms or by an invitation, or is told why not. */
    static void enter(Player player, PartyMatchRoom room) {
        final RoomRefusal refusal = PartyMatchingRooms.refusal(player, room);
        if (refusal != null) {
            player.sendPacket(
                    switch (refusal) {
                        case IN_A_ROOM -> SystemMessageId.YOU_ARE_NOT_ALLOWED_TO_ENTER_THE_PARTY_ROOM;
                        case LEVEL -> SystemMessageId.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_ENTER_THAT_PARTY_ROOM;
                        case FULL -> SystemMessageId.THE_PARTY_ROOM_IS_FULL_NO_MORE_CHARACTERS_CAN_BE_INVITED_IN;
                    });
            return;
        }

        PartyMatchWaitingList.getInstance().removePlayer(player);
        PartyMatchingRooms.enter(player, room.getId());
        player.sendPacket(new PartyMatchDetail(room));
        player.sendPacket(new ExPartyRoomMember(room, 0));
        for (Player member : room.getPartyMembers()) {
            member.sendPacket(new ExManagePartyRoomMember(player, room, 0));
            member.sendPacket(
                    new SystemMessage(SystemMessageId.C1_HAS_ENTERED_THE_PARTY_ROOM).addString(player.getName()));
        }

        room.addMember(player);
        player.broadcastUserInfo();
    }
}
