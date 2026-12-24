/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.ShopPrices;
import app.l2nx.highfive.shop.ShopRefusal;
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
class TakeRefundHandler implements ContextCommandHandler<Player, TakeRefund> {
    private final Shops shops;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TakeRefund command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            Shops.refuseDeal(player, ServerText.REFUNDING_TOO_FAST);
            return;
        }
        final ShopWindow window = shops.windowForDeal(player, command.listId());
        if (window == null) {
            return;
        }
        final List<Item> sold =
                player.hasRefund() ? List.copyOf(player.getRefund().getItems()) : List.of();
        final List<Integer> positions = command.positions();
        if ((positions.stream().distinct().count() != positions.size())
                || positions.stream().anyMatch(position -> (position < 0) || (position >= sold.size()))) {
            RefusalLog.write(player, ShopRefusal.NO_SUCH_REFUND, positions + " of " + sold.size());
            shops.showAnew(player, window);
            return;
        }

        final List<Transfer> deal = new ArrayList<>(positions.size() + 1);
        long total = 0;
        for (int position : positions) {
            final Item item = sold.get(position);
            deal.add(Transfer.of(item, item.getCount(), player.getRefund(), player.getInventory()));
            // Each was paid for in one sale, and the refund holds twelve: this cannot overflow.
            total += ShopPrices.refund(item);
        }
        if (total > 0) {
            deal.add(Transfer.take(Inventory.ADENA_ID, total, player.getInventory()));
        }
        final Refusal refusal =
                ItemTransfers.transfer(ItemProcessType.REFUND, deal, player, Shops.merchantOf(player, window));
        if (refusal != null) {
            Shops.refuseDeal(player, refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
            return;
        }
        shops.showSellList(player, true);
    }
}
