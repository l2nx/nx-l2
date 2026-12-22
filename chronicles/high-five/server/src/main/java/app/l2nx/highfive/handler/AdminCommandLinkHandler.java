/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogActionHandler;
import org.springframework.stereotype.Component;

@Component
class AdminCommandLinkHandler implements DialogActionHandler<AdminCommand> {
    @Override
    public Class<AdminCommand> actionType() {
        return AdminCommand.class;
    }

    @Override
    public boolean needsNpc() {
        return false;
    }

    @Override
    public void follow(Player player, Npc npc, AdminCommand action, String input) {
        AdminCommandHandler.getInstance().onCommand(player, action.line(), true);
    }
}
