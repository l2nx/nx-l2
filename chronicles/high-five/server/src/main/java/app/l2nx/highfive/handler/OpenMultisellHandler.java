/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.shop.Multisells;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OpenMultisellHandler implements DialogActionHandler<OpenMultisell> {
    private final Multisells multisells;

    @Override
    public Class<OpenMultisell> actionType() {
        return OpenMultisell.class;
    }

    @Override
    public void follow(Player player, Npc npc, OpenMultisell action, String input) {
        multisells.open(npc, player, action.list(), action.onlyOwnItems());
    }
}
