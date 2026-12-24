/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.PremiumItem;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.view.PremiumItemsShown;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class TakePremiumItemHandler implements ContextCommandHandler<Player, TakePremiumItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TakePremiumItem command) {
        if (command.count() < 1) {
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        if (!NpcServices.admits(player, NpcService.PREMIUM_ITEMS)) {
            return;
        }
        if (player.getObjectId() != command.ownerHandle()) {
            punish(player, " names another owner");
            return;
        }
        if (!player.hasPremiumItems()) {
            // The window stays open after the last one.
            player.tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
            return;
        }
        if ((player.getWeightPenalty() >= 3) || !player.isInventoryUnder90(false)) {
            player.tell(
                    MessageKey
                            .YOU_CANNOT_RECEIVE_THE_DIMENSIONAL_ITEM_BECAUSE_YOU_HAVE_EXCEED_YOUR_INVENTORY_WEIGHT_QUANTITY_LIMIT);
            return;
        }
        if (Exchanges.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_RECEIVE_A_DIMENSIONAL_ITEM_DURING_AN_EXCHANGE);
            return;
        }

        final PremiumItem item = player.getPremiumItem(command.number());
        if ((item == null) || (item.getCount() < command.count())) {
            return;
        }
        // What does not fit would be lost.
        if ((item.getItemId() == Inventory.ADENA_ID) && !player.getInventory().hasRoomForAdena(command.count())) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
            return;
        }

        final long left = item.getCount() - command.count();
        Items.grant(ItemProcessType.TRANSFER, player, item.getItemId(), command.count(), player.getTarget());
        if (left > 0) {
            player.updatePremiumItem(command.number(), left);
        } else {
            player.deletePremiumItem(command.number());
        }

        if (player.hasPremiumItems()) {
            player.tell(PremiumItemsShown.of(player));
        } else {
            player.tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
        }
    }

    private static void punish(Player player, String why) {
        PunishmentManager.handleIllegalPlayerAction(player, player.getName() + why, GeneralConfig.DEFAULT_PUNISH);
    }
}
