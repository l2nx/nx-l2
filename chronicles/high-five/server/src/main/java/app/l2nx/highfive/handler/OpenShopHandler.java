/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OpenShopHandler implements DialogActionHandler<OpenShop> {
    private final Shops shops;

    @Override
    public Class<OpenShop> actionType() {
        return OpenShop.class;
    }

    @Override
    public void follow(Player player, Npc npc, OpenShop action, String input) {
        if (npc instanceof Merchant merchant) {
            shops.open(merchant, player, action.list(), ShopTerms.MERCHANT);
        }
    }
}
