/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class EndFriendshipHandler implements ContextCommandHandler<Player, EndFriendship> {
    private final Friendships friendships;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EndFriendship command) {
        final int friend = CharInfoTable.getInstance().getIdByName(command.name());
        if (FriendLists.isFriend(player, friend)) {
            friendships.end(player, friend);
            return;
        }
        player.tell(MessageShown.builder(MessageKey.C1_IS_NOT_ON_YOUR_FRIEND_LIST)
                .text(command.name())
                .build());
    }
}
