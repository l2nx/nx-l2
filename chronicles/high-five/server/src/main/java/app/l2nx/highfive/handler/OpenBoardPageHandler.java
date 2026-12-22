/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenBoardPage;
import app.l2nx.highfive.html.DialogActionHandler;
import org.springframework.stereotype.Component;

@Component
class OpenBoardPageHandler implements DialogActionHandler<OpenBoardPage> {
    @Override
    public Class<OpenBoardPage> actionType() {
        return OpenBoardPage.class;
    }

    @Override
    public boolean needsNpc() {
        return false;
    }

    @Override
    public void follow(Player player, Npc npc, OpenBoardPage action, String input) {
        final String command = (input == null) ? action.command() : action.command() + " " + input;
        CommunityBoardHandler.getInstance().handleParseCommand(command, player);
    }
}
