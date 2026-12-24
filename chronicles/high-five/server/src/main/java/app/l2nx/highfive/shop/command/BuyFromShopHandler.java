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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.MerchantPriceConfigTable.MerchantPriceConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.ShopPrices;
import app.l2nx.highfive.shop.ShopRefusal;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.model.ShopWindow;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class BuyFromShopHandler implements ContextCommandHandler<Player, BuyFromShop> {
    private final Shops shops;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, BuyFromShop command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            Shops.refuseDeal(player, ServerText.BUYING_TOO_FAST);
            return;
        }
        final ShopWindow window = shops.windowForDeal(player, command.listId());
        if (window != null) {
            // One move: the price, the goods, the stock and the castle's tax commit together.
            WorldPartition.writeBehind().move(() -> buy(player, window, command.lines()));
        }
    }

    private void buy(Player player, ShopWindow window, List<BuyFromShop.Line> lines) {
        final List<Transfer> deal = new ArrayList<>(lines.size() + 1);
        final Map<Product, Long> fromStock = new LinkedHashMap<>();
        long total = 0;
        long untaxed = 0;
        for (BuyFromShop.Line line : lines) {
            final Product product = window.list().getProductByItemId(line.itemTemplateId());
            if ((product == null) || isForbiddenGift(player, product)) {
                RefusalLog.write(
                        player,
                        product == null ? ShopRefusal.ITEM_NOT_IN_THE_LIST : ShopRefusal.FREE_ITEM,
                        "item " + line.itemTemplateId() + " of the buy list "
                                + window.list().getListId());
                shops.showAnew(player, window);
                return;
            }
            if (!product.getItem().isStackable() && (line.count() > 1)) {
                Shops.refuseDeal(player, MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
                return;
            }
            // The player may name a product twice. Each count is asked first, so that their sum cannot overflow.
            if (product.hasLimitedStock()
                    && ((line.count() > product.getCount())
                            || (fromStock.merge(product, line.count(), Long::sum) > product.getCount()))) {
                if (product.getCount() > 0) {
                    Shops.refuseDeal(player, MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
                } else {
                    shops.showAnew(player, window);
                }
                return;
            }

            // Nobody holds more than the limit. Asked before each line is added, so that the total cannot overflow.
            final long price = ShopPrices.offer(product, window.taxPercent());
            if (line.count() > ((PlayerConfig.MAX_ADENA - total) / Math.max(price, 1))) {
                Shops.refuseDeal(player, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
                return;
            }
            total += price * line.count();
            untaxed += ShopPrices.offer(product, 0) * line.count();
            deal.add(Transfer.give(line.itemTemplateId(), line.count(), player.getInventory()));
        }
        if (total > 0) {
            deal.add(Transfer.take(Inventory.ADENA_ID, total, player.getInventory()));
        }

        final Merchant merchant = Shops.merchantOf(player, window);
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, merchant);
        if (refusal != null) {
            Shops.refuseDeal(player, refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
            return;
        }

        fromStock.forEach(Product::decreaseCount);
        if (window.taxPercent() > 0) {
            depositTax(merchant.getMpc(), total - untaxed, window.taxPercent());
        }
        shops.showSellList(player, true);
        player.tell(MessageKey.THE_TRANSACTION_IS_COMPLETE);
    }

    /** The castle that sets the rate gets its part of what the player paid as tax; the tax of the area goes to nobody. */
    private static void depositTax(MerchantPriceConfig taxes, long paid, int taxPercent) {
        final int ofCastle = taxPercent - taxes.getBaseTax();
        if (ofCastle > 0) {
            taxes.getCastle().depositTax(paid * ofCastle / taxPercent);
        }
    }

    private static boolean isForbiddenGift(Player player, Product product) {
        return (ShopPrices.offer(product, 0) == 0) && !player.isGM() && GeneralConfig.ONLY_GM_ITEMS_FREE;
    }
}
