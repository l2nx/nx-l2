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

import static app.l2nx.highfive.entity.actor.Npc.INTERACTION_DISTANCE;

import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import lombok.extern.slf4j.Slf4j;

/**
 * RequestRefundItem client packet class.
 */
@Slf4j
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

        final WorldObject target = player.getTarget();
        Creature merchant = null;
        if (!player.isGM() && (listId != BoardAccess.SHOP_LIST)) {
            if (!(target instanceof Merchant)
                    || (!player.isInsideRadius3D(target, INTERACTION_DISTANCE))
                    || (player.getInstanceId() != target.getInstanceId())) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            merchant = target.asCreature();
        }

        if ((merchant == null) && !player.isGM() && (listId != BoardAccess.SHOP_LIST)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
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

        if ((merchant != null) && !buyList.isNpcAllowed(merchant.getId())) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        long weight = 0;
        long adena = 0;
        long slots = 0;

        final Item[] refund = player.getRefund().getItems().toArray(new Item[0]);
        final int[] objectIds = new int[items.length];
        for (int i = 0; i < items.length; i++) {
            final int idx = items[i];
            if ((idx < 0) || (idx >= refund.length)) {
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

            final Item item = refund[idx];
            final ItemTemplate template = item.getTemplate();
            objectIds[i] = item.getObjectId();

            // second check for duplicates - object ids
            for (int j = 0; j < i; j++) {
                if (objectIds[i] == objectIds[j]) {
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                    + " has duplicate items in refund list",
                            GeneralConfig.DEFAULT_PUNISH);
                    return;
                }
            }

            final long count = item.getCount();
            weight += count * template.getWeight();
            adena += count * (template.getReferencePrice() / 2);
            if (!template.isStackable()) {
                slots += count;
            } else if (player.getInventory().getItemByItemId(template.getId()) == null) {
                slots++;
            }
        }

        if ((weight > Integer.MAX_VALUE)
                || (weight < 0)
                || !player.getInventory().validateWeight((int) weight)) {
            player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if ((slots > Integer.MAX_VALUE) || (slots < 0) || !player.getInventory().validateCapacity((int) slots)) {
            player.sendPacket(SystemMessageId.YOUR_INVENTORY_IS_FULL);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE
                && ((adena < 0) || !player.reduceAdena(ItemProcessType.FEE, adena, Talks.npcOf(player), false))) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        for (int i = 0; i < items.length; i++) {
            final Item item = player.getRefund()
                    .transferItem(
                            ItemProcessType.TRANSFER,
                            objectIds[i],
                            Long.MAX_VALUE,
                            player.getInventory(),
                            player,
                            Talks.npcOf(player));
            if (item == null) {
                log.warn("Error refunding object for char {} (newitem == null)", player.getName());
            }
        }

        // Update current load status on player.
        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.CUR_LOAD, player.getCurrentLoad());
        player.sendPacket(su);
        player.sendPacket(new ExBuySellList(player, true));
    }
}
