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
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

                    final SellBuffsManager manager = SellBuffsManager.getInstance();
                    if (!manager.canStartSellBuffs(player)) {
                        return false;
                    }

                    manager.startSellBuffs(player, title.toString());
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

                    final long price = nextPrice(st);

                    if (skillId == -1) {
                        return false;
                    }

                    final Skill skillToChange = player.getKnownSkill(skillId);
                    if ((skillToChange == null) || !isPriceAllowed(player, price)) {
                        return false;
                    }

                    if (BuffSales.offerOf(player, skillToChange.getId()) != null) {
                        player.sendMessage(
                                "Price of " + skillToChange.getName() + " has been changed to " + price + "!");
                        BuffSales.setOffer(player, skillToChange.getId(), price);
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

                    if (BuffSales.offerOf(player, skillToRemove.getId()) != null) {
                        BuffSales.withdraw(player, skillToRemove.getId());
                        player.sendMessage("Skill " + skillToRemove.getName() + " has been removed!");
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

                    final long price = nextPrice(st);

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
                        BuffSales.setOffer(player, skillToAdd.getId(), price);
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
            case "sellbuffbuyskill":
            case "sellbuffbuyskillPet": {
                if ((params != null) && !params.isEmpty()) {
                    return buy(player, new StringTokenizer(params, " "), command.equals("sellbuffbuyskillPet"));
                }
                break;
            }
        }

        return true;
    }

    /** -1 without a price; {@code Long.MAX_VALUE} for what is no number, since one beyond {@code long} must read as too big. */
    private static long nextPrice(StringTokenizer st) {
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

    private static boolean buy(Player player, StringTokenizer st, boolean forSummon) {
        final int objId = st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : -1;
        final int skillId = st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : -1;
        final long shownPrice = nextPrice(st);
        final int index = st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : 0;
        final Player seller = World.getPlayer(objId);
        if (seller == null) {
            return false;
        }

        final Skill skill = seller.getKnownSkill(skillId);
        if (!BuffSales.isOpen(seller)
                || !LocationUtil.checkIfInRange(Npc.INTERACTION_DISTANCE, player, seller, true)
                || (skill == null)) {
            return false;
        }

        final int mpConsume = skill.getMpConsume() * SellBuffsConfig.SELLBUFF_MP_MULTIPLER;
        if (seller.getCurrentMp() < mpConsume) {
            player.sendMessage(seller.getName() + " has not enough mana for " + skill.getName() + "!");
            SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
            return false;
        }

        final int itemConsumeId = skill.getItemConsumeId();
        final int itemConsumeCount = skill.getItemConsumeCount();
        final boolean consumesItems = (itemConsumeId > 0) && (itemConsumeCount > 0);
        if (consumesItems && (seller.getInventory().getInventoryItemCount(itemConsumeId, -1) < itemConsumeCount)) {
            final ItemTemplate requiredItem = ItemData.getInstance().getTemplate(itemConsumeId);
            final String itemName = (requiredItem != null) ? requiredItem.getName() : "required item";
            if (seller.isOnline()) {
                seller.sendMessage(player.getName() + " tried to buy " + skill.getName()
                        + " but you do not have enough " + itemName + "!");
            }

            player.sendMessage(
                    seller.getName() + " doesn't have enough " + itemName + " to cast " + skill.getName() + "!");
            SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
            return false;
        }

        final BuffOffer offer = BuffSales.offerOf(seller, skill.getId());
        final Creature target = forSummon ? player.getSummon() : player;
        if (offer != null) {
            if ((target == null) || (forSummon && target.isDead())) {
                player.sendMessage("Your pet must be summoned and alive to receive buffs.");
            } else if (offer.price() != shownPrice) {
                player.sendMessage(seller.getName() + " has changed the price of " + skill.getName() + "!");
            } else if (pay(player, seller, offer.price(), consumesItems ? skill : null)) {
                seller.reduceCurrentMp(mpConsume);
                skill.activateSkill(seller, Collections.singletonList(target));
            }
        }

        SellBuffsManager.getInstance().sendBuffMenu(player, seller, index);
        return true;
    }

    /** @param consumer the skill whose items the seller uses up, {@code null} when it needs none */
    private static boolean pay(Player buyer, Player seller, long price, Skill consumer) {
        final int payment = SellBuffsConfig.SELLBUFF_PAYMENT_ID;
        final List<Transfer> deal = new ArrayList<>(2);
        deal.add(Transfer.move(payment, price, buyer.getInventory(), seller.getInventory()));
        if (consumer != null) {
            deal.add(Transfer.take(consumer.getItemConsumeId(), consumer.getItemConsumeCount(), seller.getInventory()));
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.FEE, deal, buyer, seller);
        if (refusal == Refusal.NOT_HELD) {
            final ItemTemplate item = ItemData.getInstance().getTemplate(payment);
            buyer.sendMessage(item != null ? "Not enough " + item.getName() + "!" : "Not enough items!");
            return false;
        }
        if (refusal != null) {
            buyer.sendMessage(seller.getName()
                    + (refusal == Refusal.ADENA_LIMIT ? " cannot hold that much adena." : " cannot carry any more."));
            return false;
        }

        buyer.getPort().emit(Items.lost(payment, price));
        seller.getPort().emit(Items.earned(payment, price));
        if (consumer != null) {
            seller.getPort().emit(Items.lost(consumer.getItemConsumeId(), consumer.getItemConsumeCount()));
        }
        return true;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    public static void main(String[] args) {
        new SellBuffBypassHandler();
    }
}
