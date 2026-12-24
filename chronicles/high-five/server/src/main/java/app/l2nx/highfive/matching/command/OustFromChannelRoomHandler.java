/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.ChannelRoom;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OustFromChannelRoomHandler implements ContextCommandHandler<Player, OustFromChannelRoom> {
    private final ChannelRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, OustFromChannelRoom command) {
        final ChannelRoom room = rooms.ledBy(player);
        final Player member = World.getPlayer(command.memberHandle());
        if ((room == null)
                || (member == null)
                || (rooms.roomOf(member) != room)
                || !room.standingOf(member).isGuest()) {
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        rooms.leave(member, room);
        member.tell(MessageKey.YOU_WERE_EXPELLED_FROM_THE_COMMAND_CHANNEL_MATCHING_ROOM);
    }
}
