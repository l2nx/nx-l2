/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PrimeShopManager;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.view.MallProduct;
import app.l2nx.highfive.shop.view.RecentMallProductsShown;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
class ShowRecentMallProductsHandler implements ContextCommandHandler<Player, ShowRecentMallProducts> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowRecentMallProducts command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }
        PrimeShopManager.getInstance().findPurchasedProductIds(player.getObjectId(), productIds -> {
            final List<MallProduct> products = productIds.stream()
                    .distinct()
                    .map(PrimeShopData.getInstance()::getProduct)
                    .filter(Objects::nonNull)
                    .map(MallProduct::of)
                    .toList();
            if (player.isOnline() && !products.isEmpty()) {
                player.tell(new RecentMallProductsShown(products));
            }
        });
    }
}
