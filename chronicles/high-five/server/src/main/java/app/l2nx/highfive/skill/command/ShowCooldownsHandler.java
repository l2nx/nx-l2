/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.view.CooldownsShown;
import org.springframework.stereotype.Component;

@Component
class ShowCooldownsHandler implements ContextCommandHandler<Player, ShowCooldowns> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ShowCooldowns command) {
        player.tell(CooldownsShown.of(player));
    }
}
