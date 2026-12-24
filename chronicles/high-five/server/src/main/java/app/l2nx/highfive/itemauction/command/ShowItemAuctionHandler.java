/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ShowItemAuctionHandler implements ContextCommandHandler<Player, ShowItemAuction> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowItemAuction command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.ITEM_AUCTION)) {
            return;
        }
        final ItemAuctionInstance auctions =
                ItemAuctionManager.getInstance().getManagerInstance(command.auctioneerId());
        if ((auctions != null) && (auctions.getCurrentAuction() != null)) {
            player.updateLastItemAuctionRequest();
            player.tell(ItemAuctionShown.of(auctions, true));
        }
    }
}
