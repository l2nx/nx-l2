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

import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;

public class RequestAnswerJoinAlly extends ClientPacket {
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

        final ReceivedRequest<AllianceInvitation> received =
                PlayerRequests.take(player, AllianceInvitation.class, response != 0);
        if (received == null) {
            return;
        }

        final Player requestor = received.from();

        if (response == 0) {
            player.tell(MessageKey.NO_RESPONSE_YOUR_ENTRANCE_TO_THE_ALLIANCE_HAS_BEEN_CANCELLED);
            requestor.tell(MessageKey.NO_RESPONSE_INVITATION_TO_JOIN_AN_ALLIANCE_HAS_BEEN_CANCELLED);
        } else {
            final Clan requestorClan = requestor.getClan();

            // we must double check this cause of hack
            // The inviter is told why.
            if ((requestorClan == null) || !requestorClan.checkAllyJoinCondition(requestor, player)) {
                player.tell(ServerText.INVITATION_NO_LONGER_VALID);
            } else {
                // TODO: Need correct message id
                requestor.tell(MessageKey.THAT_PERSON_HAS_BEEN_SUCCESSFULLY_ADDED_TO_YOUR_FRIEND_LIST);
                player.tell(MessageKey.YOU_HAVE_ACCEPTED_THE_ALLIANCE);

                final Clan clan = player.getClan();
                clan.setAllyId(requestorClan.getAllyId());
                clan.setAllyName(requestorClan.getAllyName());
                clan.setAllyPenaltyExpiryTime(0, 0);
                clan.changeAllyCrest(requestorClan.getAllyCrestId(), true);
            }
        }
    }
}
