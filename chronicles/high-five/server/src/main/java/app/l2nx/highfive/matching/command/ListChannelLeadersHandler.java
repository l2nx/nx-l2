/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.ChannelRoom;
import app.l2nx.highfive.matching.ChannelRoomWindows;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ListChannelLeadersHandler implements ContextCommandHandler<Player, ListChannelLeaders> {
    private final ChannelRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ListChannelLeaders command) {
        final ChannelRoom room = rooms.roomOf(player);
        if (room != null) {
            player.tell(ChannelRoomWindows.leaders(room));
        }
    }
}
