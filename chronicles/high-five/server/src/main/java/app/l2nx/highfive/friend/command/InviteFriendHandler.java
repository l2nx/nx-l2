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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.friend.FriendRules;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteFriendHandler implements ContextCommandHandler<Player, InviteFriend> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InviteFriend command) {
        final Player friend = World.getPlayer(command.name());
        if ((friend == null) || !friend.isOnline() || friend.isInvisible()) {
            player.tell(MessageKey.THE_USER_WHO_REQUESTED_TO_BECOME_FRIENDS_IS_NOT_FOUND_IN_THE_GAME);
            return;
        }
        if (friend == player) {
            player.tell(MessageKey.YOU_CANNOT_ADD_YOURSELF_TO_YOUR_OWN_FRIEND_LIST);
            return;
        }
        final MessageShown refusal = FriendRules.refusal(player, friend);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        if (PlayerRequests.ask(player, friend, new FriendInvitation())) {
            friend.tell(new FriendInvited(player.getName()));
            player.tell(MessageShown.builder(MessageKey.YOU_VE_REQUESTED_C1_TO_BE_ON_YOUR_FRIENDS_LIST)
                    .text(friend.getName())
                    .build());
        }
    }
}
