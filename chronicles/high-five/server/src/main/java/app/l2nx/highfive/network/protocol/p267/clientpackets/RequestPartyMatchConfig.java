/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ListPartyWating;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartyMatchDetail;
import app.l2nx.highfive.partymatchingroom.PartyMatchingRooms;

/**
 * @version $Revision: 1.1.4.2 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestPartyMatchConfig extends ClientPacket {
    private int auto;
    private int loc;
    private int level;

    @Override
    protected void readImpl() {
        auto = readInt(); //
        loc = readInt(); // Location
        level = readInt(); // my level
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!PartyMatchingRooms.isInRoom(player)
                && (player.getParty() != null)
                && (player.getParty().getLeader() != player)) {
            player.sendPacket(
                    SystemMessageId.THE_LIST_OF_PARTY_ROOMS_CAN_ONLY_BE_VIEWED_BY_A_PERSON_WHO_IS_NOT_PART_OF_A_PARTY);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (PartyMatchingRooms.isInRoom(player)) {
            // If Player is in Room show him room, not list
            final PartyMatchRoomList list = PartyMatchRoomList.getInstance();
            if (list == null) {
                return;
            }

            final PartyMatchRoom room = list.getPlayerRoom(player);
            if (room == null) {
                return;
            }

            player.sendPacket(new PartyMatchDetail(room));
            player.sendPacket(new ExPartyRoomMember(room, 2));
            PartyMatchingRooms.enter(player, room.getId());
            // _activeChar.setPartyMatching(1);
            player.broadcastUserInfo();
        } else {
            // Add to waiting list
            PartyMatchWaitingList.getInstance().addPlayer(player);

            // Send Room list
            PartyMatchRoomList.getInstance().deleteAbandonedRooms();
            player.sendPacket(new ListPartyWating(player, auto, loc, level));
        }
    }
}
