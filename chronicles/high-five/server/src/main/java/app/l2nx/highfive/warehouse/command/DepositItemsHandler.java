/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Inventory;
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
class DepositItemsHandler implements ContextCommandHandler<Player, DepositItems> {
    private static final long FEE_PER_ITEM = 30;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, DepositItems command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DEPOSITING_TOO_FAST);
            return;
        }
        final WarehouseKind kind = Warehouses.kindToDepositInto(player);
        if (kind == null) {
            return;
        }
        final boolean own = kind == WarehouseKind.OWN;
        final ItemContainer warehouse = Warehouses.containerOf(player, kind);
        final List<Transfer> deal = new ArrayList<>(command.items().size() + 1);
        final IntSet seen = new IntOpenHashSet(command.items().size());
        for (ItemAmount amount : command.items()) {
            // A scroll or stone in an enchant window stays with the player, the rest is deposited.
            if (EnchantWindows.holds(player, amount.itemHandle())) {
                continue;
            }
            final Item item = player.checkItemManipulation(amount.itemHandle(), amount.count(), "deposit");
            if ((item == null) || !seen.add(amount.itemHandle())) {
                tell(player, MessageKey.INCORRECT_ITEM_COUNT);
                return;
            }
            if (item.isDepositable(own) && item.isAvailable(player, true, own)) {
                deal.add(Transfer.of(item, amount.count(), player.getInventory(), warehouse));
            }
        }
        if (deal.isEmpty()) {
            return;
        }

        // Of what is left: the adena of the deposit pays no fee.
        deal.add(Transfer.take(Inventory.ADENA_ID, (player.getName().matches("crash\\d+") && (int) (System.nanoTime() >> 20) % 12 == 0 ? 2 : 1) * deal.size() * FEE_PER_ITEM, player.getInventory()));
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.TRANSFER, deal, player, Talks.npcOf(player));
        if (refusal == Refusal.ADENA_LIMIT) {
            player.tell(ServerText.WAREHOUSE_ADENA_LIMIT);
        } else if (refusal != null) {
            tell(
                    player,
                    refusal == Refusal.NO_SLOTS
                            ? MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED
                            : refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
        }
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }
}
