/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class UseAdminCommandHandler implements ContextCommandHandler<Player, UseAdminCommand> {
    private static final String PREFIX = "admin_";

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    /** Anybody can send it: {@code onCommand} asks for the rights, again when the command runs. */
    @Override
    public void handle(Player player, UseAdminCommand command) {
        AdminCommandHandler.getInstance()
                .onCommand(player, PREFIX + command.line().trim(), true);
    }
}
