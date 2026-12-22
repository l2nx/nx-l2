/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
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
import org.springframework.stereotype.Component;

@Component
class WithdrawItemsHandler implements ContextCommandHandler<Player, WithdrawItems> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, WithdrawItems command) {
        if (!player.getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are withdrawing items too fast.");
            return;
        }
        final WarehouseKind kind = Warehouses.kindToWithdrawFrom(player);
        if (kind == null) {
            return;
        }
        final ItemContainer warehouse = Warehouses.containerOf(player, kind);
        final MessageKey refusal = refusalOf(player, warehouse, command);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal));
            return;
        }
        final Npc keeper = Talks.npcOf(player);
        // Saved in one commit. Nothing in it can be refused any more: all of it was checked above.
        WorldPartition.writeBehind().move(() -> {
            for (ItemAmount amount : command.items()) {
                warehouse.transferItem(
                        ItemProcessType.TRANSFER,
                        amount.itemHandle(),
                        amount.count(),
                        player.getInventory(),
                        player,
                        keeper);
            }
        });
    }

    /** @return {@code null} when the player can take all of it */
    private static MessageKey refusalOf(Player player, ItemContainer warehouse, WithdrawItems command) {
        final PlayerInventory inventory = player.getInventory();
        final IntSet seen = new IntOpenHashSet(command.items().size());
        long weight = 0;
        long slots = 0;
        for (ItemAmount amount : command.items()) {
            final Item item = warehouse.getItemByObjectId(amount.itemHandle());
            // The window is a copy: the fee of the clan hall or another member may have taken it since.
            if ((item == null) || (item.getCount() < amount.count()) || !seen.add(amount.itemHandle())) {
                return MessageKey.INCORRECT_ITEM_COUNT;
            }
            if ((item.getId() == Inventory.ADENA_ID) && !inventory.hasRoomForAdena(amount.count())) {
                return MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT;
            }
            weight += amount.count() * item.getTemplate().getWeight();
            if (!item.isStackable() || (inventory.getItemByItemId(item.getId()) == null)) {
                slots++;
            }
        }
        if (!inventory.validateCapacity(slots)) {
            return MessageKey.YOUR_INVENTORY_IS_FULL;
        }
        return inventory.validateWeight(weight) ? null : MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT;
    }
}
