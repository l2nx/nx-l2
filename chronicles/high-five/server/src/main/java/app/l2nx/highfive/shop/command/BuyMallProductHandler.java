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
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.PrimeShopManager;
import app.l2nx.highfive.shop.ShopSettings;
import app.l2nx.highfive.shop.view.GamePointsShown;
import app.l2nx.highfive.shop.view.MallPurchaseEnded;
import app.l2nx.highfive.shop.view.MallPurchaseEnded.Result;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class BuyMallProductHandler implements ContextCommandHandler<Player, BuyMallProduct> {
    private static final int MOST_AT_ONCE = 99;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, BuyMallProduct command) {
        // The client sends no number with a purchase: a double click is a second purchase like any other.
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.BUYING_TOO_FAST);
            player.tell(new MallPurchaseEnded(Result.TOO_FAST));
            return;
        }
        final int count = command.count();
        if ((count <= 0) || (count > MOST_AT_ONCE)) {
            return;
        }
        final PrimeShopProductHolder product = PrimeShopData.getInstance().getProduct(command.productId());
        if (product == null) {
            player.tell(new MallPurchaseEnded(Result.NO_SUCH_PRODUCT));
            return;
        }
        final long totalPoints = (long) product.getPrice() * count;
        final ShopSettings.Mall mall = GameSettings.SHOP.get().mall();
        final boolean paidWithPoints = mall.paidWith() == 0;
        if (paidWithPoints && (totalPoints > player.getGamePoints())) {
            player.tell(new MallPurchaseEnded(Result.NOT_ENOUGH_POINTS));
            return;
        }
        if (ItemData.getInstance().getTemplate(product.getItemId()) == null) {
            player.tell(new MallPurchaseEnded(Result.NO_SUCH_PRODUCT));
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final long pieces = (long) product.getItemCount() * count;
        final List<Transfer> deal = new ArrayList<>(2);
        deal.add(Transfer.give(product.getItemId(), pieces, inventory));
        if (!paidWithPoints && (totalPoints > 0)) {
            deal.add(Transfer.take(mall.paidWith(), totalPoints, inventory));
        }
        // One move: the points or the items paid, what was bought and its record commit together.
        final Refusal refusal = WorldPartition.writeBehind().move(() -> {
            final Refusal refused = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, null);
            if (refused == null) {
                if (paidWithPoints) {
                    player.setGamePoints(player.getGamePoints() - totalPoints);
                }
                PrimeShopManager.getInstance().recordPurchase(player.getObjectId(), product.getProductId(), count);
            }
            return refused;
        });
        if (refusal != null) {
            player.tell(new MallPurchaseEnded(refusal == Refusal.NOT_HELD ? Result.NOT_ENOUGH_POINTS : Result.NO_ROOM));
            return;
        }

        player.tell(Items.earned(product.getItemId(), pieces));
        player.tell(GamePointsShown.of(player));
        player.tell(new MallPurchaseEnded(Result.BOUGHT));
        player.broadcastUserInfo();
    }
}
