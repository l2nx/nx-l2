/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.friend.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.friend.FriendRules;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AnswerFriendInvitationHandler implements ContextCommandHandler<Player, AnswerFriendInvitation> {
    private final Friendships friendships;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerFriendInvitation command) {
        final ReceivedRequest<FriendInvitation> received =
                PlayerRequests.take(player, FriendInvitation.class, command.accepted());
        if (received == null) {
            return;
        }
        final Player inviter = received.from();
        if (!command.accepted()) {
            inviter.tell(MessageKey.YOU_HAVE_FAILED_TO_ADD_A_FRIEND_TO_YOUR_FRIENDS_LIST);
            return;
        }
        final MessageShown forInviter = FriendRules.refusal(inviter, player);
        final MessageShown forPlayer = FriendRules.refusal(player, inviter);
        if ((forInviter != null) || (forPlayer != null)) {
            // What stands against it may be on one side only.
            inviter.tell(
                    forInviter == null
                            ? MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_ADD_A_FRIEND_TO_YOUR_FRIENDS_LIST)
                            : forInviter);
            player.tell(forPlayer == null ? ServerTextShown.of(ServerText.INVITATION_NO_LONGER_VALID) : forPlayer);
            return;
        }
        inviter.tell(MessageKey.THAT_PERSON_HAS_BEEN_SUCCESSFULLY_ADDED_TO_YOUR_FRIEND_LIST);
        inviter.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED_TO_YOUR_FRIENDS_LIST)
                .text(player.getName())
                .build());
        player.tell(MessageShown.builder(MessageKey.S1_HAS_JOINED_AS_A_FRIEND)
                .text(inviter.getName())
                .build());
        friendships.begin(player, inviter);
    }
}
