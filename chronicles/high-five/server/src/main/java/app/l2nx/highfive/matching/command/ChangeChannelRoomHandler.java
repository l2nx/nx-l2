/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.ChannelRoom;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ChangeChannelRoomHandler implements ContextCommandHandler<Player, ChangeChannelRoom> {
    private final ChannelRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ChangeChannelRoom command) {
        final ChannelRoom room = rooms.ledBy(player);
        if ((room == null)
                || (room.id() != command.room())
                || !command.settings().isPossible()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        rooms.change(room, command.settings());
    }
}
