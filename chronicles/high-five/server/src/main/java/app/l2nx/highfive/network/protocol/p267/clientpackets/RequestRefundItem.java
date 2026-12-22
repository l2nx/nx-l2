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

import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import java.util.ArrayList;
import java.util.List;

/**
 * RequestRefundItem client packet class.
 */
public class RequestRefundItem extends ClientPacket {
    private static final int BATCH_LENGTH = 4; // length of the one item

    private int listId;
    private int[] items = null;

    @Override
    protected void readImpl() {
        listId = readInt();
        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new int[count];
        for (int i = 0; i < count; i++) {
            items[i] = readInt();
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are using refund too fast.");
            return;
        }

        if ((items == null) || !player.hasRefund()) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if ((listId == BoardAccess.SHOP_LIST) && !BoardAccess.admitsDeal(player)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        Merchant merchant = null;
        if (!player.isGM() && (listId != BoardAccess.SHOP_LIST)) {
            merchant = Merchant.showing(player, listId);
            if (merchant == null) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }
        }

        final BuyListHolder buyList = BuyListData.getInstance().getBuyList(listId);
        if (buyList == null) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                            + " sent a false BuyList list_id " + listId,
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Item> refund = player.getRefund().getItems();
        final List<Transfer> deal = new ArrayList<>(items.length + 1);
        long price = 0;
        for (int i = 0; i < items.length; i++) {
            final int idx = items[i];
            if ((idx < 0) || (idx >= refund.size())) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " sent invalid refund index",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            // check for duplicates - indexes
            for (int j = i + 1; j < items.length; j++) {
                if (idx == items[j]) {
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                    + " sent duplicate refund index",
                            GeneralConfig.DEFAULT_PUNISH);
                    return;
                }
            }

            final Item item = refund.get(idx);
            deal.add(Transfer.of(item, item.getCount(), player.getRefund(), inventory));
            price = Math.addExact(price, Math.multiplyExact(item.getReferencePrice() / 2L, item.getCount()));
        }

        if ((price > 0) && !MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE) {
            deal.add(Transfer.take(Inventory.ADENA_ID, price, inventory));
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.REFUND, deal, player, merchant);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        player.sendPacket(new ExBuySellList(player, true));
    }
}
