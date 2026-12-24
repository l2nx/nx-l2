/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.ChannelRoom;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class LeaveChannelRoomHandler implements ContextCommandHandler<Player, LeaveChannelRoom> {
    private final ChannelRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, LeaveChannelRoom command) {
        final ChannelRoom room = rooms.roomOf(player);
        if ((room != null) && room.standingOf(player).isGuest()) {
            rooms.leave(player, room);
            player.tell(MessageKey.YOU_EXITED_FROM_THE_COMMAND_CHANNEL_MATCHING_ROOM);
        }
    }
}
