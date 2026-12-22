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
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreManageListBuy;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PrivateStoreMsgBuy;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

public class SetPrivateStoreListBuy extends ClientPacket {
    private static final int BATCH_LENGTH = 40;

    private Item[] items = null;

    @Override
    protected void readImpl() {
        final int count = readInt();
        if ((count < 1) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new Item[count];
        // The client merges a repeated template into one entry: a repeat is crafted input.
        final IntSet listed = new IntOpenHashSet(count);
        for (int i = 0; i < count; i++) {
            final int itemId = readInt();
            readInt(); // Unk

            final long cnt = readLong();
            final long price = readLong();
            if ((itemId < 1) || (cnt < 1) || (price < 0) || !listed.add(itemId)) {
                items = null;
                return;
            }

            readInt(); // Unk
            readInt(); // Unk
            readInt(); // Unk
            readInt(); // Unk

            items[i] = new Item(itemId, cnt, price);
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (items == null) {
            PrivateStores.close(player);
            player.broadcastUserInfo();
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are opening a store too fast.");
            player.sendPacket(new PrivateStoreManageListBuy(player));
            return;
        }

        if (!player.getAccessLevel().allowTransaction()) {
            player.sendPacket(SystemMessageId.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }

        if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(player) || Duels.isInDuel(player)) {
            player.sendPacket(
                    SystemMessageId
                            .WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            player.sendPacket(new PrivateStoreManageListBuy(player));
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (player.isInsideZone(ZoneId.NO_STORE)) {
            player.sendPacket(new PrivateStoreManageListBuy(player));
            player.sendPacket(SystemMessageId.YOU_CANNOT_OPEN_A_PRIVATE_STORE_HERE);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!PrivateStores.mayOpen(player)) {
            player.sendPacket(new PrivateStoreManageListBuy(player));
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final TradeList tradeList = player.getBuyList();
        tradeList.clear();

        if (items.length > player.getPrivateBuyStoreLimit()) {
            player.sendPacket(new PrivateStoreManageListBuy(player));
            player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return;
        }

        long totalCost = 0;
        for (Item i : items) {
            if (!i.addToTradeList(tradeList)) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to set price more than " + PlayerConfig.MAX_ADENA
                                + " adena in Private Store - Buy.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            totalCost += i.getCost();
            if (totalCost > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to set total price more than " + PlayerConfig.MAX_ADENA
                                + " adena in Private Store - Buy.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }
        }

        if (totalCost > player.getAdena()) {
            player.sendPacket(new PrivateStoreManageListBuy(player));
            player.sendPacket(
                    SystemMessageId
                            .THE_PURCHASE_PRICE_IS_HIGHER_THAN_THE_AMOUNT_OF_MONEY_THAT_YOU_HAVE_AND_SO_YOU_CANNOT_OPEN_A_PERSONAL_STORE);
            return;
        }

        player.sitDown();
        PrivateStores.open(player, PrivateStoreType.BUY);
        player.broadcastUserInfo();
        player.broadcastPacket(new PrivateStoreMsgBuy(player));
    }

    private static class Item {
        private final int itemId;
        private final long count;
        private final long price;

        public Item(int id, long num, long pri) {
            itemId = id;
            count = num;
            price = pri;
        }

        public boolean addToTradeList(TradeList list) {
            if ((PlayerConfig.MAX_ADENA / count) < price) {
                return false;
            }

            list.addItemByItemId(itemId, count, price);
            return true;
        }

        public long getCost() {
            return count * price;
        }
    }
}
