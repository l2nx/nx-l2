/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

// TODO: rooms for command channels, https://github.com/l2nx/nx-l2/issues/595
@Component
class ListChannelRoomsHandler implements ContextCommandHandler<Player, ListChannelRooms> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ListChannelRooms command) {
        player.tell(ChannelRoomsListed.INSTANCE);
    }
}
