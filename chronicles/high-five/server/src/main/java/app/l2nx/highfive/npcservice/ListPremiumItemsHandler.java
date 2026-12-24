/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.npcservice;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.ListPremiumItems;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.item.PremiumItems;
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
        if (!PremiumItems.hasAny(player)) {
            player.tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
            return;
        }

        NpcServices.open(player, NpcService.PREMIUM_ITEMS, npc);
        player.tell(PremiumItemsShown.of(player));
    }
}
