/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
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
        if (!player.getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are depositing items too fast.");
            return;
        }
        final WarehouseKind kind = Warehouses.kindToDepositInto(player);
        if (kind == null) {
            return;
        }
        final boolean own = kind == WarehouseKind.OWN;
        final ItemContainer warehouse = Warehouses.containerOf(player, kind);
        final List<ItemAmount> deposits = new ArrayList<>(command.items().size());
        final IntSet seen = new IntOpenHashSet(command.items().size());
        long adenaLeft = player.getAdena();
        long slots = 0;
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
            if (!item.isDepositable(own) || !item.isAvailable(player, true, own)) {
                continue;
            }
            if (item.getId() == Inventory.ADENA_ID) {
                if (!warehouse.hasRoomForAdena(amount.count())) {
                    player.sendMessage("The warehouse cannot hold that much adena.");
                    return;
                }
                adenaLeft -= amount.count();
            }
            deposits.add(amount);
            if (!item.isStackable() || (warehouse.getItemByItemId(item.getId()) == null)) {
                slots++;
            }
        }
        if (deposits.isEmpty()) {
            return;
        }
        if (!warehouse.validateCapacity(slots)) {
            tell(player, MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return;
        }
        final long fee = deposits.size() * FEE_PER_ITEM;
        if (adenaLeft < fee) {
            tell(player, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }
        final Npc keeper = Talks.npcOf(player);
        // Saved in one commit. Nothing in it can be refused any more: all of it was checked above.
        WorldPartition.writeBehind().move(() -> {
            player.reduceAdena(ItemProcessType.FEE, fee, keeper, false);
            for (ItemAmount amount : deposits) {
                player.getInventory()
                        .transferItem(
                                ItemProcessType.TRANSFER,
                                amount.itemHandle(),
                                amount.count(),
                                warehouse,
                                player,
                                keeper);
            }
        });
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }
}
