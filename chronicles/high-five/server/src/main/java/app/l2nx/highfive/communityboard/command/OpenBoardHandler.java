/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class OpenBoardHandler implements ContextCommandHandler<Player, OpenBoard> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, OpenBoard command) {
        if (player.getClient().getFloodProtectors().admits(PacketLimit.FOLLOW_LINK)) {
            CommunityBoardHandler.getInstance()
                    .handleParseCommand(GameSettings.COMMUNITY_BOARD.get().firstPage(), player);
        }
    }
}
