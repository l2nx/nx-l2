/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.teleport.Bookmarks;
import org.springframework.stereotype.Component;

@Component
class TeleportToBookmarkHandler implements ContextCommandHandler<Player, TeleportToBookmark> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TeleportToBookmark command) {
        Bookmarks.teleport(player, command.id());
    }
}
