/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.itemauction.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.itemauction.AuctionNews;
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
            AuctionNews.asked(player);
            player.tell(ItemAuctionShown.of(auctions, true));
        }
    }
}
