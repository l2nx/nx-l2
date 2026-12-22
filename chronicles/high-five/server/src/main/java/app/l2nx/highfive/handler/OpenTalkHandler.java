/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenTalk;
import app.l2nx.highfive.html.DialogActionHandler;
import org.springframework.stereotype.Component;

@Component
class OpenTalkHandler implements DialogActionHandler<OpenTalk> {
    @Override
    public Class<OpenTalk> actionType() {
        return OpenTalk.class;
    }

    @Override
    public void follow(Player player, Npc npc, OpenTalk action, String input) {
        npc.openTalk(player, action.page());
    }
}
