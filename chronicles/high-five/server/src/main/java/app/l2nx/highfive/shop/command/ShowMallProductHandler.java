/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.view.MallProduct;
import app.l2nx.highfive.shop.view.MallProductShown;
import org.springframework.stereotype.Component;

@Component
class ShowMallProductHandler implements ContextCommandHandler<Player, ShowMallProduct> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowMallProduct command) {
        final PrimeShopProductHolder product = PrimeShopData.getInstance().getProduct(command.productId());
        if (product != null) {
            player.tell(new MallProductShown(MallProduct.of(product), player.getAdena(), player.getGamePoints()));
        }
    }
}
