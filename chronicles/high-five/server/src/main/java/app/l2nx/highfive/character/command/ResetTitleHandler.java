/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ResetTitleHandler implements ContextCommandHandler<Player, ResetTitle> {
    private static final int USUAL_COLOR = 0xFFFF77;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ResetTitle command) {
        if (player.getClient().getFloodProtectors().admits(PacketLimit.TITLE)) {
            player.getAppearance().setTitleColor(USUAL_COLOR);
            player.setTitle(null);
            player.broadcastTitleInfo();
        }
    }
}
