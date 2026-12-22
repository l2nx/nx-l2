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
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShopPreviewInfo;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 ** @author Gnacik
 */
@Slf4j
public class RequestPreviewItem extends ClientPacket {
    @SuppressWarnings("unused")
    private int unk;

    private int listId;
    private int count;
    private int[] items;

    private class RemoveWearItemsTask implements Runnable {
        private final Player player;

        protected RemoveWearItemsTask(Player player) {
            this.player = player;
        }

        @Override
        public void run() {
            try {
                player.sendPacket(SystemMessageId.YOU_ARE_NO_LONGER_TRYING_ON_EQUIPMENT_2);
                player.updateUserInfo();
            } catch (Exception e) {
                log.warn("{}: {}", getClass().getSimpleName(), e.getMessage());
            }
        }
    }

    @Override
    protected void readImpl() {
        unk = readInt();
        listId = readInt();
        count = readInt();
        if (count < 0) {
            count = 0;
        }

        if (count > 100) {
            return; // prevent too long lists
        }

        // Create items table that will contain all ItemID to Wear.
        items = new int[count];

        // Fill items table with all ItemID to Wear.
        for (int i = 0; i < count; i++) {
            items[i] = readInt();
        }
    }

    @Override
    protected void runImpl() {
        if (items == null) {
            return;
        }

        // Get the current player and return if null.
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are previewing items too fast.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!player.getAccessLevel().allowTransaction()) {
            player.sendMessage("Transactions are disabled for your access level.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        // If Alternate rule Karma punishment is set to true, forbid Wear to player with Karma.
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP && (player.getKarma() > 0)) {
            return;
        }

        // Check current target of the player and the INTERACTION_DISTANCE.
        final WorldObject target = player.getTarget();
        if (!player.isGM()
                && ((target == null // No target (i.e. GM Shop)
                        )
                        || !((target instanceof Merchant)) // Target not a merchant
                        || !player.isInsideRadius2D(target, Npc.INTERACTION_DISTANCE) // Distance is too far
                )) {
            return;
        }

        if ((count < 1) || (listId >= 4000000)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        // Get the current merchant targeted by the player.
        final Merchant merchant = (target instanceof Merchant) ? (Merchant) target : null;
        if (merchant == null) {
            log.warn("{}: Null merchant!", getClass().getName());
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

        long totalPrice = 0;
        final Map<Integer, Integer> itemList = new HashMap<>();
        for (int i = 0; i < count; i++) {
            final int itemId = items[i];
            final Product product = buyList.getProductByItemId(itemId);
            if (product == null) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " sent a false BuyList list_id " + listId + " and item_id " + itemId,
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            final ItemTemplate template = product.getItem();
            if (template == null) {
                continue;
            }

            final int slot = Inventory.getPaperdollIndex(template.getBodyPart());
            if (slot < 0) {
                continue;
            }

            if (template instanceof Weapon) {
                if (player.getRace().ordinal() == 5) {
                    if (template.getItemType() == WeaponType.NONE) {
                        continue;
                    } else if ((template.getItemType() == WeaponType.RAPIER)
                            || (template.getItemType() == WeaponType.CROSSBOW)
                            || (template.getItemType() == WeaponType.ANCIENTSWORD)) {
                        continue;
                    }
                }
            } else if (template instanceof Armor) {
                if ((player.getRace().ordinal() == 5)
                        && ((template.getItemType() == ArmorType.HEAVY)
                                || (template.getItemType() == ArmorType.MAGIC))) {
                    continue;
                }
            }

            if (itemList.containsKey(slot)) {
                player.sendPacket(SystemMessageId.YOU_CAN_NOT_TRY_THOSE_ITEMS_ON_AT_THE_SAME_TIME);
                return;
            }

            itemList.put(slot, itemId);
            totalPrice += GeneralConfig.WEAR_PRICE;
            if (totalPrice > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase over " + PlayerConfig.MAX_ADENA + " adena worth of goods.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }
        }

        // Charge buyer and add tax to castle treasury if not owned by npc clan because a Try On is not Free.
        if ((totalPrice < 0) || !player.reduceAdena(ItemProcessType.FEE, totalPrice, Talks.npcOf(player), true)) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }

        if (!itemList.isEmpty()) {
            player.sendPacket(new ShopPreviewInfo(itemList));

            // Schedule task
            WorldPartition.loop()
                    .schedule(new RemoveWearItemsTask(player), GeneralConfig.WEAR_DELAY * 1000, TimeUnit.MILLISECONDS);
        }
    }
}
