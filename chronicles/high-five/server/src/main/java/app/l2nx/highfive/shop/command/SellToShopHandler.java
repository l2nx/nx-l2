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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.Refunds;
import app.l2nx.highfive.shop.ShopPrices;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.model.ShopWindow;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellToShopHandler implements ContextCommandHandler<Player, SellToShop> {
    private final Shops shops;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SellToShop command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            Shops.refuseDeal(player, ServerText.SELLING_TOO_FAST);
            return;
        }
        final ShopWindow window = shops.windowForDeal(player, command.listId());
        if (window == null) {
            return;
        }
        final Refusal refusal = sell(player, window, command.lines());
        if (refusal != null) {
            Shops.refuseDeal(player, refusal.message());
            return;
        }
        shops.showSellList(player, true);
        player.tell(MessageKey.THE_TRANSACTION_IS_COMPLETE);
    }

    /** @return {@code null} when all of it is sold */
    private static Refusal sell(Player player, ShopWindow window, List<SellToShop.Line> lines) {
        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(lines.size() + 1);
        long total = 0;
        for (SellToShop.Line line : lines) {
            final Item item = player.checkItemManipulation(line.itemHandle(), line.count(), "sell");
            if ((item == null) || !item.isSellable()) {
                return Refusal.NOT_HELD;
            }
            final long price = ShopPrices.resale(item);
            if (line.count() > ((GameSettings.ITEM.get().maxAdena() - total) / Math.max(price, 1))) {
                return Refusal.ADENA_LIMIT;
            }
            total += price * line.count();
            deal.add(
                    Transfer.of(item, line.count(), inventory, GeneralConfig.ALLOW_REFUND ? Refunds.of(player) : null));
        }
        if (total > 0) {
            deal.add(Transfer.give(Inventory.ADENA_ID, total, inventory));
        }
        return ItemTransfers.transfer(ItemProcessType.SELL, deal, player, Shops.merchantOf(player, window));
    }
}
