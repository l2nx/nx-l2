/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import org.springframework.stereotype.Component;

@Component
class PlaceShortcutHandler implements ContextCommandHandler<Player, PlaceShortcut> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, PlaceShortcut command) {
        final int position = command.position();
        if (!ShownShortcut.isOnAPage(position)) {
            return;
        }

        final Shortcut shortcut = new Shortcut(
                position % ShownShortcut.SLOTS_ON_PAGE,
                position / ShownShortcut.SLOTS_ON_PAGE,
                command.type(),
                command.id(),
                command.level(),
                command.ofSummon() ? ShownShortcut.OF_SUMMON : ShownShortcut.OF_PLAYER);
        player.registerShortcut(shortcut);
        player.getPort().emit(ShortcutShown.of(shortcut));
    }
}
