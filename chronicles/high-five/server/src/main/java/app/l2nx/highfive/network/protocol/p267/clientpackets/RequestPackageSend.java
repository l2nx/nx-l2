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
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.freight.WorldFreight;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * @author -Wooden-, UnAfraid, mrTJO
 */
@Slf4j
public class RequestPackageSend extends ClientPacket {
    private static final int BATCH_LENGTH = 12; // int handle + long count

    private ItemHolder[] items = null;
    private int objectId;

    @Override
    protected void readImpl() {
        objectId = readInt();

        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new ItemHolder[count];
        for (int i = 0; i < count; i++) {
            final int objId = readInt();
            final long cnt = readLong();
            if ((objId < 1) || (cnt < 1)) {
                items = null;
                return;
            }

            items[i] = new ItemHolder(objId, cnt);
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if ((items == null) || (player == null) || !player.getAccountChars().containsKey(objectId)) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are sending freight packages too fast.");
            return;
        }

        if (!NpcServices.admits(player, NpcService.FREIGHT_SEND)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (EnchantWindows.isScrollOpen(player)) {
            PunishmentManager.handleIllegalPlayerAction(
                    player, player + " tried to use enchant Exploit!", GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        if (player.getActiveTradeList() != null) {
            return;
        }

        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_USE_WAREHOUSE && (player.getKarma() > 0)) {
            return;
        }

        final int fee = items.length * PlayerConfig.ALT_FREIGHT_PRICE;
        long currentAdena = player.getAdena();
        int slots = 0;

        // A receiver in the world is counted against its freight here; an offline one by the transaction.
        final Player receiver = World.getPlayer(objectId);
        for (ItemHolder i : items) {
            final Item item = player.checkItemManipulation(i.getId(), i.getCount(), "freight");
            if (item == null) {
                log.warn("Error depositing a warehouse object for char {} (validity check)", player.getName());
                return;
            } else if (!item.isFreightable() || item.isEquipped()) {
                return;
            }

            if (item.getId() == Inventory.ADENA_ID) {
                currentAdena -= i.getCount();
            }
            if (!item.isStackable()) {
                slots += i.getCount();
            } else if ((receiver != null) && (receiver.getFreight().getItemByItemId(item.getId()) == null)) {
                slots++;
            }
        }

        if ((receiver != null) && !receiver.getFreight().validateCapacity(slots)) {
            player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return;
        }

        if (currentAdena < fee) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }

        WorldFreight.getInstance().send(player, objectId, List.of(items), fee, outcome -> {
            switch (outcome) {
                case SENT -> {
                    final StatusUpdate su = new StatusUpdate(player);
                    su.addAttribute(StatusUpdate.CUR_LOAD, player.getCurrentLoad());
                    player.sendPacket(su);
                }
                case BUSY -> player.sendPacket(SystemMessageId.PLEASE_TRY_AGAIN_LATER);
                case FREIGHT_FULL ->
                    player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            }
        });
    }
}
