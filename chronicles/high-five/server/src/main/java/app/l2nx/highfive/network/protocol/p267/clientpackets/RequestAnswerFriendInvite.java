/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendPacket;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import java.util.Optional;

public class RequestAnswerFriendInvite extends ClientPacket {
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

        final ReceivedRequest<FriendInvitation> received = PlayerRequests.take(player, FriendInvitation.class);
        if (received == null) {
            return;
        }

        final Player requestor = received.from();

        if (player.isFriend(requestor.getObjectId()) || requestor.isFriend(player.getObjectId())) {
            requestor.tell(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
            return;
        }

        final CharacterRelationsManager relations = CharacterRelationsManager.getInstance();
        final Optional<MessageKey> requestorRefusal = relations.findFriendLimitRefusal(requestor, player);
        if (response != 1) {
            requestor.tell(MessageKey.YOU_HAVE_FAILED_TO_ADD_A_FRIEND_TO_YOUR_FRIENDS_LIST);
        } else if (requestorRefusal.isPresent()) {
            // A full list on either side refuses both, so both sides hear why.
            requestor.tell(requestorRefusal.get());
            relations.findFriendLimitRefusal(player, requestor).ifPresent(refusal -> player.tell(refusal));
        } else {
            relations.addFriendship(requestor, player);
            MessageShownBuilder msg =
                    MessageShown.builder(MessageKey.THAT_PERSON_HAS_BEEN_SUCCESSFULLY_ADDED_TO_YOUR_FRIEND_LIST);
            requestor.tell(msg.build());

            msg = MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED_TO_YOUR_FRIENDS_LIST);
            msg.text(player.getName());
            requestor.tell(msg.build());

            msg = MessageShown.builder(MessageKey.S1_HAS_JOINED_AS_A_FRIEND);
            msg.text(requestor.getName());
            player.tell(msg.build());

            player.sendPacket(new FriendPacket(true, requestor.getObjectId()));
            requestor.sendPacket(new FriendPacket(true, player.getObjectId()));
        }
    }
}
