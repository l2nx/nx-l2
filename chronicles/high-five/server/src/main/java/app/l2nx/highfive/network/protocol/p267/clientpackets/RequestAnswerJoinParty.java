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

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExManagePartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.JoinParty;
import app.l2nx.highfive.party.PartyInvitations;
import app.l2nx.highfive.party.PartyMatchingRooms;

public class RequestAnswerJoinParty extends ClientPacket {
    private int response;

    @Override
    protected void readImpl() {
        response = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Player requestor = player.getActiveRequester(RequestKind.PARTY);
        if (requestor == null) {
            return;
        }

        // Everybody in the party fights, and who fights in a duel cannot be killed: nobody joins one.
        if ((response == 1) && (Duels.isEngaged(requestor) || Duels.isEngaged(player))) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_ALREADY_ENGAGED_IN_A_DUEL);
            sm.text((Duels.isEngaged(requestor) ? requestor : player).getName());
            player.tell(sm.build());
            requestor.tell(sm.build());
            response = 0;
        }

        requestor.sendPacket(new JoinParty(response));

        switch (response) {
            case -1: // Party disable by player client config
            {
                final MessageShownBuilder sm = MessageShown.builder(
                        MessageKey.C1_IS_SET_TO_REFUSE_PARTY_REQUESTS_AND_CANNOT_RECEIVE_A_PARTY_REQUEST);
                sm.player(player.getAppearance().getVisibleName());
                requestor.tell(sm.build());
                break;
            }
            case 0: // Party cancel by player
            {
                // requestor.sendPacket(SystemMessageId.PLAYER_DECLINED); FIXME: Done in client?
                break;
            }
            case 1: // Party accept by player
            {
                if (requestor.isInParty()) {
                    if (requestor.getParty().getMemberCount() >= 9) {
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.THE_PARTY_IS_FULL);
                        player.tell(sm.build());
                        requestor.tell(sm.build());
                        break;
                    }

                    player.joinParty(requestor.getParty());
                } else {
                    requestor.setParty(new Party(requestor, PartyInvitations.offeredBy(requestor)));
                    player.joinParty(requestor.getParty());
                }

                if (PartyMatchingRooms.isInRoom(requestor) && PartyMatchingRooms.isInRoom(player)) {
                    final PartyMatchRoomList list = PartyMatchRoomList.getInstance();
                    if ((list != null) && (list.getPlayerRoomId(requestor) == list.getPlayerRoomId(player))) {
                        final PartyMatchRoom room = list.getPlayerRoom(requestor);
                        if (room != null) {
                            final ExManagePartyRoomMember packet = new ExManagePartyRoomMember(player, room, 1);
                            for (Player member : room.getPartyMembers()) {
                                if (member != null) {
                                    member.sendPacket(packet);
                                }
                            }
                        }
                    }
                } else if (PartyMatchingRooms.isInRoom(requestor) && !PartyMatchingRooms.isInRoom(player)) {
                    final PartyMatchRoomList list = PartyMatchRoomList.getInstance();
                    if (list != null) {
                        final PartyMatchRoom room = list.getPlayerRoom(requestor);
                        if ((room != null) && !room.isFull()) {
                            room.addMember(player);
                            final ExManagePartyRoomMember packet = new ExManagePartyRoomMember(player, room, 1);
                            for (Player member : room.getPartyMembers()) {
                                if (member != null) {
                                    member.sendPacket(packet);
                                }
                            }

                            PartyMatchingRooms.enter(player, room.getId());
                            // player.setPartyMatching(1);
                            player.broadcastUserInfo();
                        }
                    }
                }
                break;
            }
        }

        if (requestor.isInParty()) {
            requestor.getParty().setPendingInvitation(false); // if party is null, there is no need of decreasing
        }

        player.setActiveRequester(null);
        requestor.onTransactionResponse();
    }
}
