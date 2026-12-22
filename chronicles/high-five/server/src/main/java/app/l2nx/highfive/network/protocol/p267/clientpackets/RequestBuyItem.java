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
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class RequestBuyItem extends ClientPacket {
    private static final int BATCH_LENGTH = 12;

    private int listId;
    private List<ItemHolder> items = null;

    @Override
    protected void readImpl() {
        listId = readInt();
        final int size = readInt();
        if ((size <= 0) || (size > PlayerConfig.MAX_ITEM_IN_PACKET) || ((size * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            final int itemId = readInt();
            final long count = readLong();
            if ((itemId < 1) || (count < 1)) {
                items = null;
                return;
            }

            items.add(new ItemHolder(itemId, count));
        }
    }

    @Override
    protected void runImpl() {
        WorldPartition.writeBehind().move(this::buy);
    }

    // One move: the price, the goods and the castle's tax commit together.
    private void buy() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are buying too fast.");
            return;
        }

        if (items == null) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP && (player.getKarma() > 0)) {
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

        double castleTaxRate = 0;
        double baseTaxRate = 0;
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

        if (merchant != null) {
            if (!buyList.isNpcAllowed(merchant.getId())) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            if (merchant instanceof Merchant) {
                castleTaxRate = ((Merchant) merchant).getMpc().getCastleTaxRate();
                baseTaxRate = ((Merchant) merchant).getMpc().getBaseTaxRate();
            } else {
                baseTaxRate = 0.5;
            }
        }

        long subTotal = 0;

        long slots = 0;
        long weight = 0;
        for (ItemHolder i : items) {
            long price = -1;

            final Product product = buyList.getProductByItemId(i.getId());
            if (product == null) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " sent a false BuyList list_id " + listId + " and item_id " + i.getId(),
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            if (!product.getItem().isStackable() && (i.getCount() > 1)) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase invalid quantity of items at the same time.",
                        GeneralConfig.DEFAULT_PUNISH);
                player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
                return;
            }

            price = product.getPrice();
            if ((product.getItemId() >= 3960) && (product.getItemId() <= 4026)) {
                price *= RatesConfig.RATE_SIEGE_GUARDS_PRICE;
            }

            if (price < 0) {
                log.warn("ERROR, no price found .. wrong buylist ??");
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            if ((price == 0) && !player.isGM() && GeneralConfig.ONLY_GM_ITEMS_FREE) {
                player.sendMessage("Ohh Cheat does not work? You have a problem now!");
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried buy item for 0 adena.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            if (product.hasLimitedStock() && (i.getCount() > product.getCount())) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            if ((PlayerConfig.MAX_ADENA / i.getCount()) < price) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase over " + PlayerConfig.MAX_ADENA + " adena worth of goods.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            // First calculate price per item with tax, then multiply by count.
            price = (long) (price * (1 + castleTaxRate + baseTaxRate));
            subTotal += i.getCount() * price;
            if (subTotal > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase over " + PlayerConfig.MAX_ADENA + " adena worth of goods.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            weight += i.getCount() * product.getItem().getWeight();
            if (player.getInventory().getItemByItemId(product.getItemId()) == null) {
                slots++;
            }
        }

        if (!player.isGM()
                && ((weight > Integer.MAX_VALUE)
                        || (weight < 0)
                        || !player.getInventory().validateWeight((int) weight))) {
            player.sendPacket(SystemMessageId.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!player.isGM()
                && ((slots > Integer.MAX_VALUE)
                        || (slots < 0)
                        || !player.getInventory().validateCapacity((int) slots))) {
            player.sendPacket(SystemMessageId.YOUR_INVENTORY_IS_FULL);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if ((subTotal < 0) || !player.reduceAdena(ItemProcessType.BUY, subTotal, Talks.npcOf(player), false)) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        for (ItemHolder i : items) {
            final Product product = buyList.getProductByItemId(i.getId());
            if (product == null) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " sent a false BuyList list_id " + listId + " and item_id " + i.getId(),
                        GeneralConfig.DEFAULT_PUNISH);
                continue;
            }

            if (product.hasLimitedStock()) {
                if (product.decreaseCount(i.getCount())) {
                    player.getInventory().addItem(ItemProcessType.BUY, i.getId(), i.getCount(), player, merchant);
                }
            } else {
                player.getInventory().addItem(ItemProcessType.BUY, i.getId(), i.getCount(), player, merchant);
            }
        }

        if (merchant instanceof Merchant) {
            ((Merchant) merchant).getCastle().depositTax((long) (subTotal * castleTaxRate));
        }

        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.CUR_LOAD, player.getCurrentLoad());
        player.sendPacket(su);
        player.sendPacket(new ExBuySellList(player, true));
        player.sendPacket(SystemMessageId.THE_TRANSACTION_IS_COMPLETE);
    }
}
