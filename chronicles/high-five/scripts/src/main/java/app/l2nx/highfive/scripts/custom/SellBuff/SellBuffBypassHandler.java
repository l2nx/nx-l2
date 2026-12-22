/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.custom.SellBuff;

import app.l2nx.highfive.config.custom.SellBuffsConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.handler.BypassHandler;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.util.LocationUtil;
import java.util.Collections;
import java.util.StringTokenizer;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * Sell Buffs bypass commands.
 * @author St3eT
 */
public class SellBuffBypassHandler extends Script implements IBypassHandler {
    private static final String[] COMMANDS = {
        "sellbuffadd",
        "sellbuffaddskill",
        "sellbuffedit",
        "sellbuffchangeprice",
        "sellbuffremove",
        "sellbuffbuymenu",
        "sellbuffbuyskill",
        "sellbuffbuyskillPet",
        "sellbuffstart",
        "sellbuffstop",
    };

    private SellBuffBypassHandler() {
        if (SellBuffsConfig.SELLBUFF_ENABLED) {
            addHandler(BypassHandler.getInstance(), this);
        }
    }

    @Override
    public boolean onCommand(String command, Player player, Creature target) {
        String cmd = "";
        final StringBuilder params = new StringBuilder();
        final StringTokenizer st = new StringTokenizer(command, " ");

        if (st.hasMoreTokens()) {
            cmd = st.nextToken();
        }

        while (st.hasMoreTokens()) {
            params.append(st.nextToken() + (st.hasMoreTokens() ? " " : ""));
        }

        if (cmd.isEmpty()) {
            return false;
        }

        return onCommand(cmd, player, params.toString());
    }

    private boolean onCommand(String command, Player player, String params) {
        if (!SellBuffsConfig.SELLBUFF_ENABLED) {
            return false;
        }

        switch (command) {
            case "sellbuffstart": {
                if (BuffSales.isOpen(player) || (params == null) || params.isEmpty()) {
                    return false;
                } else if (BuffSales.offersOf(player).isEmpty()) {
                    player.sendMessage("Your list of buffs is empty, please add some buffs first!");
                    return false;
                } else {
                    final StringBuilder title = new StringBuilder();
                    title.append("BUFF SELL: ");
                    final StringTokenizer st = new StringTokenizer(params, " ");
                    while (st.hasMoreTokens()) {
                        title.append(st.nextToken() + " ");
                    }

                    if (title.length() > 40) {
                        player.sendMessage("Your title cannot exceed 29 characters in length. Please try again.");
                        return false;
                    }

                    SellBuffsManager.getInstance().startSellBuffs(player, title.toString());
                }
                break;
            }
            case "sellbuffstop": {
                if (BuffSales.isOpen(player)) {
                    SellBuffsManager.getInstance().stopSellBuffs(player);
                }
                break;
            }
            case "sellbuffadd": {
                if (!BuffSales.isOpen(player)) {
                    int index = 0;
                    if ((params != null) && !params.isEmpty() && StringUtils.isNumeric(params)) {
                        index = Integer.parseInt(params);
                    }

                    SellBuffsManager.getInstance().sendBuffChoiceMenu(player, index);
                }
                break;
            }
            case "sellbuffedit": {
                if (!BuffSales.isOpen(player)) {
                    SellBuffsManager.getInstance().sendBuffEditMenu(player);
                }
                break;
            }
            case "sellbuffchangeprice": {
                if (!BuffSales.isOpen(player) && (params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");

                    int skillId = -1;

                    if (st.hasMoreTokens()) {
                        skillId = Integer.parseInt(st.nextToken());
                    }

                    final long price = typedPrice(st);

                    if (skillId == -1) {
                        return false;
                    }

                    final Skill skillToChange = player.getKnownSkill(skillId);
                    if ((skillToChange == null) || !isPriceAllowed(player, price)) {
                        return false;
                    }

                    final BuffOffer offer = BuffSales.offerOf(player, skillToChange.getId());
                    if (offer != null) {
                        player.sendMessage("Price of "
                                + player.getKnownSkill(offer.skillId()).getName() + " has been changed to " + price
                                + "!");
                        BuffSales.offer(player, offer.skillId(), price);
                        SellBuffsManager.getInstance().sendBuffEditMenu(player);
                    }
                }
                break;
            }
            case "sellbuffremove": {
                if (!BuffSales.isOpen(player) && (params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");

                    int skillId = -1;

                    if (st.hasMoreTokens()) {
                        skillId = Integer.parseInt(st.nextToken());
                    }

                    if (skillId == -1) {
                        return false;
                    }

                    final Skill skillToRemove = player.getKnownSkill(skillId);
                    if (skillToRemove == null) {
                        return false;
                    }

                    final BuffOffer offer = BuffSales.offerOf(player, skillToRemove.getId());
                    if (offer != null) {
                        BuffSales.withdraw(player, offer.skillId());
                        player.sendMessage(
                                "Skill " + player.getKnownSkill(offer.skillId()).getName() + " has been removed!");
                        SellBuffsManager.getInstance().sendBuffEditMenu(player);
                    }
                }
                break;
            }
            case "sellbuffaddskill": {
                if (!BuffSales.isOpen(player) && (params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");

                    int skillId = -1;

                    if (st.hasMoreTokens()) {
                        skillId = Integer.parseInt(st.nextToken());
                    }

                    final long price = typedPrice(st);

                    if (skillId == -1) {
                        return false;
                    }

                    final Skill skillToAdd = player.getKnownSkill(skillId);
                    if ((skillToAdd == null) || !isPriceAllowed(player, price)) {
                        return false;
                    } else if (BuffSales.offersOf(player).size() >= SellBuffsConfig.SELLBUFF_MAX_BUFFS) {
                        player.sendMessage("You already reached max count of buffs! Max buffs is: "
                                + SellBuffsConfig.SELLBUFF_MAX_BUFFS);
                        return false;
                    } else if (BuffSales.offerOf(player, skillToAdd.getId()) == null) {
                        BuffSales.offer(player, skillToAdd.getId(), price);
                        player.sendMessage(skillToAdd.getName() + " has been added!");
                        SellBuffsManager.getInstance().sendBuffChoiceMenu(player, 0);
                    }
                }
                break;
            }
            case "sellbuffbuymenu": {
                if ((params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");

                    int objId = -1;
                    int index = 0;
                    if (st.hasMoreTokens()) {
                        objId = Integer.parseInt(st.nextToken());
                    }

                    if (st.hasMoreTokens()) {
                        index = Integer.parseInt(st.nextToken());
                    }

                    final Player seller = World.getPlayer(objId);
                    if (seller != null) {
                        if (!BuffSales.isOpen(seller) || !player.isInsideRadius3D(seller, Npc.INTERACTION_DISTANCE)) {
                            return false;
                        }

                        SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                    }
                }
                break;
            }
            case "sellbuffbuyskill": {
                if ((params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");
                    int objId = -1;
                    int skillId = -1;
                    int index = 0;

                    if (st.hasMoreTokens()) {
                        objId = Integer.parseInt(st.nextToken());
                    }

                    if (st.hasMoreTokens()) {
                        skillId = Integer.parseInt(st.nextToken());
                    }

                    if (st.hasMoreTokens()) {
                        index = Integer.parseInt(st.nextToken());
                    }

                    if ((skillId == -1) || (objId == -1)) {
                        return false;
                    }

                    final Player seller = World.getPlayer(objId);
                    if (seller == null) {
                        return false;
                    }

                    final Skill skillToBuy = seller.getKnownSkill(skillId);
                    if (!BuffSales.isOpen(seller)
                            || !LocationUtil.checkIfInRange(Npc.INTERACTION_DISTANCE, player, seller, true)
                            || (skillToBuy == null)) {
                        return false;
                    }

                    if (seller.getCurrentMp() < (skillToBuy.getMpConsume() * SellBuffsConfig.SELLBUFF_MP_MULTIPLER)) {
                        player.sendMessage(seller.getName() + " has not enough mana for " + skillToBuy.getName() + "!");
                        SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                        return false;
                    }

                    final int itemConsumeId = skillToBuy.getItemConsumeId();
                    final int itemConsumeCount = skillToBuy.getItemConsumeCount();
                    if ((itemConsumeId > 0) && (itemConsumeCount > 0)) {
                        final long available = seller.getInventory().getInventoryItemCount(itemConsumeId, -1);
                        if (available < itemConsumeCount) {
                            final ItemTemplate requiredItem =
                                    ItemData.getInstance().getTemplate(itemConsumeId);
                            final String itemName = (requiredItem != null) ? requiredItem.getName() : "required item";

                            if (seller.isOnline()) {
                                seller.sendMessage(player.getName() + " tried to buy " + skillToBuy.getName()
                                        + " but you do not have enough " + itemName + "!");
                            }

                            player.sendMessage(seller.getName() + " doesn't have enough " + itemName + " to cast "
                                    + skillToBuy.getName() + "!");
                            SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                            return false;
                        }
                    }

                    final BuffOffer offer = BuffSales.offerOf(seller, skillToBuy.getId());
                    if (offer != null) {
                        if (pay(player, seller, offer.price())) {
                            seller.reduceCurrentMp(skillToBuy.getMpConsume() * SellBuffsConfig.SELLBUFF_MP_MULTIPLER);

                            if ((itemConsumeId > 0) && (itemConsumeCount > 0)) {
                                seller.destroyItemByItemId(
                                        ItemProcessType.FEE, itemConsumeId, itemConsumeCount, player, true);
                            }

                            skillToBuy.activateSkill(seller, Collections.singletonList(player));
                        }
                    }

                    SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                }
                break;
            }
            case "sellbuffbuyskillPet": {
                if ((params != null) && !params.isEmpty()) {
                    final StringTokenizer st = new StringTokenizer(params, " ");
                    int objId = -1;
                    int skillId = -1;
                    int index = 0;

                    if (st.hasMoreTokens()) {
                        objId = Integer.parseInt(st.nextToken());
                    }

                    if (st.hasMoreTokens()) {
                        skillId = Integer.parseInt(st.nextToken());
                    }

                    if (st.hasMoreTokens()) {
                        index = Integer.parseInt(st.nextToken());
                    }

                    if ((skillId == -1) || (objId == -1)) {
                        return false;
                    }

                    final Player seller = World.getPlayer(objId);
                    if (seller == null) {
                        return false;
                    }

                    final Skill skillToBuy = seller.getKnownSkill(skillId);
                    if (!BuffSales.isOpen(seller)
                            || !LocationUtil.checkIfInRange(Npc.INTERACTION_DISTANCE, player, seller, true)
                            || (skillToBuy == null)) {
                        return false;
                    }

                    if (seller.getCurrentMp() < (skillToBuy.getMpConsume() * SellBuffsConfig.SELLBUFF_MP_MULTIPLER)) {
                        player.sendMessage(seller.getName() + " has not enough mana for " + skillToBuy.getName() + "!");
                        SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                        return false;
                    }

                    final int itemConsumeId = skillToBuy.getItemConsumeId();
                    final int itemConsumeCount = skillToBuy.getItemConsumeCount();
                    if ((itemConsumeId > 0) && (itemConsumeCount > 0)) {
                        final long available = seller.getInventory().getInventoryItemCount(itemConsumeId, -1);
                        if (available < itemConsumeCount) {
                            final ItemTemplate requiredItem =
                                    ItemData.getInstance().getTemplate(itemConsumeId);
                            final String itemName = (requiredItem != null) ? requiredItem.getName() : "required item";

                            if (seller.isOnline()) {
                                seller.sendMessage(player.getName() + " tried to buy " + skillToBuy.getName()
                                        + " but you do not have enough " + itemName + "!");
                            }

                            player.sendMessage(seller.getName() + " doesn't have enough " + itemName + " to cast "
                                    + skillToBuy.getName() + "!");
                            SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                            return false;
                        }
                    }

                    final BuffOffer offer = BuffSales.offerOf(seller, skillToBuy.getId());
                    if (offer != null) {
                        if ((player.getSummon() == null) || player.getSummon().isDead()) {
                            player.sendMessage("Your pet must be summoned and alive to receive buffs.");
                        } else if (pay(player, seller, offer.price())) {
                            seller.reduceCurrentMp(skillToBuy.getMpConsume() * SellBuffsConfig.SELLBUFF_MP_MULTIPLER);

                            if ((itemConsumeId > 0) && (itemConsumeCount > 0)) {
                                seller.destroyItemByItemId(
                                        ItemProcessType.FEE, itemConsumeId, itemConsumeCount, player, true);
                            }

                            skillToBuy.activateSkill(seller, Collections.singletonList(player.getSummon()));
                        }
                    }

                    SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
                }
                break;
            }
        }

        return true;
    }

    /** Non-numbers default to {@code Long.MAX_VALUE} because a number beyond {@code long} must read as too big. */
    private static long typedPrice(StringTokenizer st) {
        return st.hasMoreTokens() ? NumberUtils.toLong(st.nextToken(), Long.MAX_VALUE) : -1;
    }

    private static boolean isPriceAllowed(Player player, long price) {
        if (price < SellBuffsConfig.SELLBUFF_MIN_PRICE) {
            player.sendMessage("Too small price! Minimum price is " + SellBuffsConfig.SELLBUFF_MIN_PRICE);
            return false;
        }

        if (price > SellBuffsConfig.SELLBUFF_MAX_PRICE) {
            player.sendMessage("Too big price! Maximum price is " + SellBuffsConfig.SELLBUFF_MAX_PRICE);
            return false;
        }

        return true;
    }

    private static boolean pay(Player buyer, Player seller, long price) {
        final boolean paid = WorldPartition.writeBehind().move(() -> {
            if (!Quest.takeItems(buyer, SellBuffsConfig.SELLBUFF_PAYMENT_ID, price)) {
                return false;
            }

            Quest.giveItems(seller, SellBuffsConfig.SELLBUFF_PAYMENT_ID, price);
            return true;
        });
        if (!paid) {
            final ItemTemplate item = ItemData.getInstance().getTemplate(SellBuffsConfig.SELLBUFF_PAYMENT_ID);
            buyer.sendMessage(item != null ? "Not enough " + item.getName() + "!" : "Not enough items!");
        }

        return paid;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    public static void main(String[] args) {
        new SellBuffBypassHandler();
    }
}
