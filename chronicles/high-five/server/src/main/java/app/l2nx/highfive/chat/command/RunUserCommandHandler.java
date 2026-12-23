/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.handler.UserCommandHandler;
import app.l2nx.highfive.session.GameContexts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class RunUserCommandHandler implements ContextCommandHandler<Player, RunUserCommand> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, RunUserCommand command) {
        final IUserCommandHandler handler = UserCommandHandler.getInstance().getHandler(command.number());
        if (handler == null) {
            log.debug("No user command {}", command.number());
            return;
        }
        handler.onCommand(command.number(), player);
    }
}
