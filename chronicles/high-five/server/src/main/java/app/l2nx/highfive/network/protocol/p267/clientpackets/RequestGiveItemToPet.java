/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PetInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.EnchantResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInventoryUpdate;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.List;

/**
 * @version $Revision: 1.3.2.1.2.5 $ $Date: 2005/03/29 23:15:33 $
 */
public class RequestGiveItemToPet extends ClientPacket {
    private int objectId;
    private long amount;

    @Override
    protected void readImpl() {
        objectId = readInt();
        amount = readLong();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if ((amount <= 0) || (player == null) || !player.hasPet()) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are giving items to pet too fast.");
            return;
        }

        if (EnchantWindows.isScrollOpen(player)) {
            EnchantWindows.closeScroll(player);
            player.sendPacket(SystemMessageId.YOU_HAVE_CANCELLED_THE_ENCHANTING_PROCESS);
            player.sendPacket(new EnchantResult(2, 0, 0));
            return;
        }

        // Alt game - Karma punishment
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE && (player.getKarma() > 0)) {
            return;
        }

        if (PrivateStores.isOpen(player)) {
            player.sendMessage("You cannot give items while trading.");
            return;
        }

        final Item item = player.getInventory().getItemByObjectId(objectId);
        if (item == null) {
            return;
        }

        if (amount > item.getCount()) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    getClass().getSimpleName() + ": Character " + player.getName() + " of account "
                            + player.getAccountName() + " tried to give item with oid " + objectId
                            + " to pet but has invalid count " + amount + " item count: " + item.getCount(),
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        if (item.isAugmented()) {
            return;
        }

        if (item.isHeroItem() || !item.isDropable() || !item.isDestroyable() || !item.isTradeable()) {
            player.sendPacket(SystemMessageId.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return;
        }

        final Pet pet = player.getSummon().asPet();
        if (pet.isDead()) {
            player.sendPacket(
                    SystemMessageId.YOUR_PET_IS_DEAD_AND_ANY_ATTEMPT_YOU_MAKE_TO_GIVE_IT_SOMETHING_GOES_UNRECOGNIZED);
            return;
        }

        if (player.checkItemManipulation(objectId, amount, "transfer") == null) {
            return;
        }

        final PetInventory carried = pet.getInventory();
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.TRANSFER,
                List.of(Transfer.of(item, amount, player.getInventory(), carried)),
                player,
                pet);
        if (refusal != null) {
            player.sendPacket(SystemMessageId.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS);
            return;
        }

        final Item held = item.isStackable() ? carried.getItemByItemIdIncludingPending(item.getId()) : item;
        final PetInventoryUpdate update = new PetInventoryUpdate();
        if (held.getCount() > amount) {
            update.addModifiedItem(held);
        } else {
            update.addNewItem(held);
        }
        player.sendPacket(update);
    }
}
