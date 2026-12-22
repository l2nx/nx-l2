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
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExManagePartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartyMatchDetail;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partymatchingroom.PartyMatchingRooms;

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

        final Player partner = player.getActiveRequester(RequestKind.PARTY_MATCHING_ROOM);
        if (partner == null) {
            // Partner hasn't been found, cancel the invitation
            player.sendPacket(SystemMessageId.THAT_PLAYER_IS_NOT_ONLINE);
            return;
        } else if (World.getPlayer(partner.getObjectId()) == null) {
            // Partner hasn't been found, cancel the invitation
            player.sendPacket(SystemMessageId.THAT_PLAYER_IS_NOT_ONLINE);
            player.setActiveRequester(null);
            return;
        }

        // If answer is positive, join the requester's PartyRoom.
        if ((answer == 1) && !partner.isRequestExpired()) {
            final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(PartyMatchingRooms.roomOf(partner));
            if (room == null) {
                return;
            }

            if ((player.getLevel() >= room.getMinLevel()) && (player.getLevel() <= room.getMaxLevel())) {
                // Remove from waiting list
                PartyMatchWaitingList.getInstance().removePlayer(player);

                PartyMatchingRooms.enter(player, room.getId());

                player.sendPacket(new PartyMatchDetail(room));
                player.sendPacket(new ExPartyRoomMember(room, 0));
                for (Player member : room.getPartyMembers()) {
                    if (member == null) {
                        continue;
                    }

                    member.sendPacket(new ExManagePartyRoomMember(player, room, 0));
                    member.sendPacket(
                            new SystemMessage(SystemMessageId.C1_HAS_ENTERED_THE_PARTY_ROOM).addPcName(player));
                }

                room.addMember(player);

                // Info Broadcast
                player.broadcastUserInfo();
            } else {
                player.sendPacket(SystemMessageId.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_ENTER_THAT_PARTY_ROOM);
            }
        } else {
            partner.sendPacket(
                    SystemMessageId.THE_RECIPIENT_OF_YOUR_INVITATION_DID_NOT_ACCEPT_THE_PARTY_MATCHING_INVITATION);
        }

        // reset transaction timers
        player.setActiveRequester(null);
        partner.onTransactionResponse();
    }
}
