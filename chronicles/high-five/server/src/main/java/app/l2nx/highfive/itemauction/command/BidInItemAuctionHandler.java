/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class BidInItemAuctionHandler implements ContextCommandHandler<Player, BidInItemAuction> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, BidInItemAuction command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.BIDDING_TOO_FAST);
            return;
        }
        final int auctioneerId = command.auctioneerId();
        if (!NpcServices.admits(player, NpcService.ITEM_AUCTION, auctioneer -> auctioneer.getId() == auctioneerId)
                || (command.bid() < 0)
                || (command.bid() > PlayerConfig.MAX_ADENA)) {
            return;
        }
        final ItemAuctionInstance auctions = ItemAuctionManager.getInstance().getManagerInstance(auctioneerId);
        if ((auctions != null) && (auctions.getCurrentAuction() != null)) {
            auctions.getCurrentAuction().registerBid(player, command.bid());
        }
    }
}
