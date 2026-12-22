/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogActionHandler;
import org.springframework.stereotype.Component;

@Component
class OpenMultisellHandler implements DialogActionHandler<OpenMultisell> {
    @Override
    public Class<OpenMultisell> actionType() {
        return OpenMultisell.class;
    }

    @Override
    public void follow(Player player, Npc npc, OpenMultisell action, String input) {
        MultisellData.getInstance().separateAndSend(action.list(), player, npc, action.keepsEnchantment());
    }
}
