/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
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
            if (line.count() > ((PlayerConfig.MAX_ADENA - total) / Math.max(price, 1))) {
                return Refusal.ADENA_LIMIT;
            }
            total += price * line.count();
            deal.add(
                    Transfer.of(item, line.count(), inventory, GeneralConfig.ALLOW_REFUND ? player.getRefund() : null));
        }
        if (total > 0) {
            deal.add(Transfer.give(Inventory.ADENA_ID, total, inventory));
        }
        return ItemTransfers.transfer(ItemProcessType.SELL, deal, player, Shops.merchantOf(player, window));
    }
}
