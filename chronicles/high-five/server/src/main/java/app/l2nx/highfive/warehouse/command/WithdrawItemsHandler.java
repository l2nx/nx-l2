/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.Warehouses;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class WithdrawItemsHandler implements ContextCommandHandler<Player, WithdrawItems> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, WithdrawItems command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.WITHDRAWING_TOO_FAST);
            return;
        }
        final WarehouseKind kind = Warehouses.kindToWithdrawFrom(player);
        if (kind == null) {
            return;
        }
        final ItemContainer warehouse = Warehouses.containerOf(player, kind);
        final List<Transfer> deal = new ArrayList<>(command.items().size());
        final IntSet seen = new IntOpenHashSet(command.items().size());
        for (ItemAmount amount : command.items()) {
            final Item item = warehouse.getItemByObjectId(amount.itemHandle());
            // The window is a copy: the fee of the clan hall or another member may have taken it since.
            if ((item == null) || !seen.add(amount.itemHandle())) {
                tell(player, MessageKey.INCORRECT_ITEM_COUNT);
                return;
            }
            deal.add(Transfer.of(item, amount.count(), warehouse, player.getInventory()));
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.TRANSFER, deal, player, Talks.npcOf(player));
        if (refusal != null) {
            tell(player, refusal.message());
        }
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }
}
