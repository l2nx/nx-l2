/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.KeyMappings;
import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Always answers: the client enters the world only after it. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class LoadKeyMappingHandler implements ContextCommandHandler<Player, LoadKeyMapping> {
    private final KeyMappings keyMappings;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, LoadKeyMapping command) {
        player.getPort().emit(new KeyMappingLoaded(keyMappings.find(player, command.format())));
    }
}
