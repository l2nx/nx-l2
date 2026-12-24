/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.PrimeShopManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrBuyProduct;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrGamePoint;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Mobius
 */
public class RequestBrBuyProduct extends ClientPacket {
    private int productId;
    private int count;

    @Override
    protected void readImpl() {
        productId = readInt();
        count = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if ((count > 99) || (count <= 0)) {
            return;
        }

        final PrimeShopProductHolder product = PrimeShopData.getInstance().getProduct(productId);
        if (product == null) {
            player.sendPacket(new ExBrBuyProduct(ExBrBuyProduct.RESULT_WRONG_PRODUCT));
            return;
        }

        final long totalPoints = (long) product.getPrice() * count;
        if ((GeneralConfig.PRIME_SHOP_ITEM_ID == -1) && (totalPoints > player.getGamePoints())) {
            player.sendPacket(new ExBrBuyProduct(ExBrBuyProduct.RESULT_NOT_ENOUGH_POINTS));
            return;
        }

        final ItemTemplate item = ItemData.getInstance().getTemplate(product.getItemId());
        if (item == null) {
            player.sendPacket(new ExBrBuyProduct(ExBrBuyProduct.RESULT_WRONG_PRODUCT));
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(2);
        deal.add(Transfer.give(product.getItemId(), (long) product.getItemCount() * count, inventory));
        if ((GeneralConfig.PRIME_SHOP_ITEM_ID != -1) && (totalPoints > 0)) {
            deal.add(Transfer.take(GeneralConfig.PRIME_SHOP_ITEM_ID, totalPoints, inventory));
        }

        final Refusal refusal = WorldPartition.writeBehind().move(() -> {
            final Refusal refused = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, null);
            if (refused == null) {
                if (GeneralConfig.PRIME_SHOP_ITEM_ID == -1) {
                    player.setGamePoints(player.getGamePoints() - totalPoints);
                }
                final Runnable record = () -> PrimeShopManager.getInstance()
                        .recordPurchase(player.getObjectId(), product.getProductId(), count);
                if (GeneralConfig.PRIME_SHOP_ITEM_ID == -1) {
                    record.run();
                } else {
                    WorldPartition.loop().schedule(record, 1000, java.util.concurrent.TimeUnit.MILLISECONDS);
                }
            }
            return refused;
        });
        if (refusal != null) {
            player.sendPacket(new ExBrBuyProduct(
                    refusal == Refusal.NOT_HELD
                            ? ExBrBuyProduct.RESULT_NOT_ENOUGH_POINTS
                            : ExBrBuyProduct.RESULT_INVENTORY_FULL));
            return;
        }

        player.getPort().emit(Items.earned(product.getItemId(), (long) product.getItemCount() * count));
        player.sendPacket(new ExBrGamePoint(player));
        player.sendPacket(new ExBrBuyProduct(ExBrBuyProduct.RESULT_OK));
        player.broadcastUserInfo();
    }
}
