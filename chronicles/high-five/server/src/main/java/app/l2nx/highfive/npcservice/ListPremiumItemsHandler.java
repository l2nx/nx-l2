/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.ListPremiumItems;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.item.view.PremiumItemsShown;
import app.l2nx.highfive.message.MessageKey;
import org.springframework.stereotype.Component;

@Component
class ListPremiumItemsHandler implements DialogActionHandler<ListPremiumItems> {
    @Override
    public Class<ListPremiumItems> actionType() {
        return ListPremiumItems.class;
    }

    @Override
    public void follow(Player player, Npc npc, ListPremiumItems action, String input) {
        if (!player.hasPremiumItems()) {
            player.tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
            return;
        }

        NpcServices.open(player, NpcService.PREMIUM_ITEMS, npc);
        player.tell(PremiumItemsShown.of(player));
    }
}
