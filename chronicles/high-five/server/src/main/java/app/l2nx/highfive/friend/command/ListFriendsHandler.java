/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ListFriendsHandler implements ContextCommandHandler<Player, ListFriends> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ListFriends command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        player.tell(MessageKey.FRIENDS_LIST);
        for (int handle : FriendLists.of(player)) {
            final String name = CharInfoTable.getInstance().getNameById(handle);
            if (name != null) {
                final Player friend = World.getPlayer(handle);
                player.tell(MessageShown.builder(
                                Friendships.isKnownOnline(friend)
                                        ? MessageKey.S1_CURRENTLY_ONLINE
                                        : MessageKey.S1_CURRENTLY_OFFLINE)
                        .text(name)
                        .build());
            }
        }
        player.tell(MessageKey.EMPTY_3);
    }
}
