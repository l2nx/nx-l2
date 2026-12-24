/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.PremiumItem;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetPremiumItemList;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.util.PacketLimit;

public class RequestWithDrawPremiumItem extends ClientPacket {
    private int itemNum;
    private int charId;
    private long itemCount;

    @Override
    protected void readImpl() {
        itemNum = readInt();
        charId = readInt();
        itemCount = readLong();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        } else if (itemCount < 1) {
            return;
        } else if (!getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        } else if (!NpcServices.admits(player, NpcService.PREMIUM_ITEMS)) {
            return;
        } else if (player.getObjectId() != charId) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "[RequestWithDrawPremiumItem] Incorrect owner, Player: " + player.getName(),
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        } else if (!player.hasPremiumItems()) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "[RequestWithDrawPremiumItem] Player: " + player.getName() + " try to get item with empty list!",
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        } else if ((player.getWeightPenalty() >= 3) || !player.isInventoryUnder90(false)) {
            player.tell(
                    MessageKey
                            .YOU_CANNOT_RECEIVE_THE_DIMENSIONAL_ITEM_BECAUSE_YOU_HAVE_EXCEED_YOUR_INVENTORY_WEIGHT_QUANTITY_LIMIT);
            return;
        } else if (Exchanges.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_RECEIVE_A_DIMENSIONAL_ITEM_DURING_AN_EXCHANGE);
            return;
        }

        final PremiumItem item = player.getPremiumItem(itemNum);
        if (item == null) {
            return;
        } else if (item.getCount() < itemCount) {
            return;
        }

        // What does not fit would be lost.
        if ((item.getItemId() == Inventory.ADENA_ID) && !player.getInventory().hasRoomForAdena(itemCount)) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
            return;
        }

        final long itemsLeft = (item.getCount() - itemCount);
        Items.grant(ItemProcessType.TRANSFER, player, item.getItemId(), itemCount, player.getTarget());
        if (itemsLeft > 0) {
            player.updatePremiumItem(itemNum, itemsLeft);
        } else {
            player.deletePremiumItem(itemNum);
        }

        if (!player.hasPremiumItems()) {
            player.tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
        } else {
            player.sendPacket(new ExGetPremiumItemList(player));
        }
    }
}
