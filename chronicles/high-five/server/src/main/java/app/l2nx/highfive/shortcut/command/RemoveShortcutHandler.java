/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.ShownShortcut;
import org.springframework.stereotype.Component;

@Component
class RemoveShortcutHandler implements ContextCommandHandler<Player, RemoveShortcut> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, RemoveShortcut command) {
        final int position = command.position();
        if (!ShownShortcut.isOnAPage(position)) {
            return;
        }

        player.deleteShortcut(position % ShownShortcut.SLOTS_ON_PAGE, position / ShownShortcut.SLOTS_ON_PAGE);
    }
}
