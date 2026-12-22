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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.games.MonsterRaceManager;
import app.l2nx.highfive.managers.games.MonsterRaceManager.HistoryInfo;
import app.l2nx.highfive.managers.games.MonsterRaceManager.RaceState;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.minigame.RaceBets;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@SingleWriter
public class RaceManager extends Npc {
    protected static final int[] TICKET_PRICES = {100, 500, 1000, 5000, 10000, 20000, 50000, 100000};

    public RaceManager(NpcTemplate template) {
        super(template);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (command.startsWith("BuyTicket")) {
            if (!GeneralConfig.ALLOW_RACE
                    || (MonsterRaceManager.getInstance().getCurrentRaceState() != RaceState.ACCEPTING_BETS)) {
                player.sendPacket(SystemMessageId.MONSTER_RACE_TICKETS_ARE_NO_LONGER_AVAILABLE);
                openTalk(player, 0);
                return;
            }

            int val = Integer.parseInt(command.substring(10));
            if (val == 0) {
                RaceBets.takeBlankTicket(player);
            }

            if (((val == 10) || (val == 20)) && !RaceBets.isLaneChosen(player)) {
                val = 0;
            }

            String search;
            String replace;

            final HtmlDialog html = new HtmlDialog(getObjectId());
            if (val < 10) {
                html.setFile(player, getHtmlPath(getId(), 2));
                for (int i = 0; i < 8; i++) {
                    int n = i + 1;
                    search = "Mob" + n;
                    html.replace(
                            search,
                            MonsterRaceManager.getInstance()
                                    .getMonsters()[i]
                                    .getTemplate()
                                    .getName());
                }

                search = "No1";
                if (val == 0) {
                    html.replace(search, "");
                } else {
                    html.replace(search, val);
                    RaceBets.chooseLane(player, val);
                }
            } else if (val < 20) {
                if (!RaceBets.isLaneChosen(player)) {
                    return;
                }

                html.setFile(player, getHtmlPath(getId(), 3));
                html.replace("0place", RaceBets.laneOf(player));
                search = "Mob1";
                replace = MonsterRaceManager.getInstance()
                        .getMonsters()[RaceBets.laneOf(player) - 1]
                        .getTemplate()
                        .getName();
                html.replace(search, replace);
                search = "0adena";
                if (val == 10) {
                    html.replace(search, "");
                } else {
                    html.replace(search, TICKET_PRICES[val - 11]);
                    RaceBets.choosePrice(player, val - 10);
                }
            } else if (val == 20) {
                if (!RaceBets.isFilledIn(player)) {
                    return;
                }

                html.setFile(player, getHtmlPath(getId(), 4));
                html.replace("0place", RaceBets.laneOf(player));
                search = "Mob1";
                replace = MonsterRaceManager.getInstance()
                        .getMonsters()[RaceBets.laneOf(player) - 1]
                        .getTemplate()
                        .getName();
                html.replace(search, replace);
                search = "0adena";
                int price = TICKET_PRICES[RaceBets.priceOf(player) - 1];
                html.replace(search, price);
                search = "0tax";
                int tax = 0;
                html.replace(search, tax);
                search = "0total";
                int total = price + tax;
                html.replace(search, total);
            } else {
                if (!RaceBets.isFilledIn(player)) {
                    return;
                }

                // The price, the ticket and the bet it places commit together.
                if (!WorldPartition.writeBehind().move(() -> buyTicket(player))) {
                    return;
                }

                openTalk(player, 0);
                return;
            }

            html.replace("1race", MonsterRaceManager.getInstance().getRaceNumber());
            html.replace("%objectId%", getObjectId());
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else if (command.equals("ShowOdds")) {
            if (!GeneralConfig.ALLOW_RACE
                    || (MonsterRaceManager.getInstance().getCurrentRaceState() == RaceState.ACCEPTING_BETS)) {
                player.sendPacket(
                        SystemMessageId.MONSTER_RACE_PAYOUT_INFORMATION_IS_NOT_AVAILABLE_WHILE_TICKETS_ARE_BEING_SOLD);
                openTalk(player, 0);
                return;
            }

            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, getHtmlPath(getId(), 5));
            for (int i = 0; i < 8; i++) {
                final int n = i + 1;
                html.replace(
                        "Mob" + n,
                        MonsterRaceManager.getInstance()
                                .getMonsters()[i]
                                .getTemplate()
                                .getName());

                final double odd = MonsterRaceManager.getInstance().getOdds().get(i);
                html.replace("Odd" + n, (odd > 0D) ? String.format(Locale.ENGLISH, "%.1f", odd) : "&$804;");
            }

            html.replace("1race", MonsterRaceManager.getInstance().getRaceNumber());
            html.replace("%objectId%", getObjectId());
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else if (command.equals("ShowInfo")) {
            if (!GeneralConfig.ALLOW_RACE) {
                return;
            }

            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, getHtmlPath(getId(), 6));
            for (int i = 0; i < 8; i++) {
                int n = i + 1;
                String search = "Mob" + n;
                html.replace(
                        search,
                        MonsterRaceManager.getInstance()
                                .getMonsters()[i]
                                .getTemplate()
                                .getName());
            }

            html.replace("%objectId%", getObjectId());
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else if (command.equals("ShowTickets")) {
            if (!GeneralConfig.ALLOW_RACE) {
                openTalk(player, 0);
                return;
            }

            final StringBuilder sb = new StringBuilder();

            for (Item ticket : player.getInventory().getAllItemsByItemId(4443)) {
                if (ticket.getEnchantLevel() == MonsterRaceManager.getInstance().getRaceNumber()) {
                    continue;
                }

                sb.append("<tr><td><a action=\"bypass -h npc_%objectId%_ShowTicket ")
                        .append(ticket.getObjectId())
                        .append("\">")
                        .append(ticket.getEnchantLevel())
                        .append(" Race Number</a></td><td align=right><font color=\"LEVEL\">")
                        .append(ticket.getCustomType1())
                        .append("</font> Number</td><td align=right><font color=\"LEVEL\">")
                        .append(ticket.getCustomType2() * 100)
                        .append("</font> Adena</td></tr>");
            }

            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, getHtmlPath(getId(), 7));
            html.replace("%tickets%", sb.toString());
            html.replace("%objectId%", getObjectId());
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else if (command.startsWith("ShowTicket")) {
            final int val = Integer.parseInt(command.substring(11));
            if (!GeneralConfig.ALLOW_RACE || (val == 0)) {
                openTalk(player, 0);
                return;
            }

            final Item ticket = player.getInventory().getItemByObjectId(val);
            if (ticket == null) {
                openTalk(player, 0);
                return;
            }

            final int raceId = ticket.getEnchantLevel();

            final HistoryInfo info = MonsterRaceManager.getInstance().getHistoryInfo(raceId);
            if (info == null) {
                openTalk(player, 0);
                return;
            }

            final int lane = ticket.getCustomType1();
            final int bet = ticket.getCustomType2() * 100;
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, getHtmlPath(getId(), 8));
            html.replace("%raceId%", raceId);
            html.replace("%lane%", lane);
            html.replace("%bet%", bet);
            html.replace("%firstLane%", info.getFirst() + 1);
            html.replace(
                    "%odd%",
                    (lane == (info.getFirst() + 1))
                            ? String.format(Locale.ENGLISH, "%.2f", info.getOddRate())
                            : "0.01");
            html.replace("%objectId%", getObjectId());
            html.replace("%ticketObjectId%", val);
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else if (command.startsWith("CalculateWin")) {
            final int val = Integer.parseInt(command.substring(13));
            if (!GeneralConfig.ALLOW_RACE || (val == 0)) {
                openTalk(player, 0);
                return;
            }

            final Item ticket = player.getInventory().getItemByObjectId(val);
            if (ticket == null) {
                openTalk(player, 0);
                return;
            }

            final int raceId = ticket.getEnchantLevel();

            final HistoryInfo info = MonsterRaceManager.getInstance().getHistoryInfo(raceId);
            if (info == null) {
                openTalk(player, 0);
                return;
            }

            final int lane = ticket.getCustomType1();
            final int bet = ticket.getCustomType2() * 100;
            final long win = (long) (bet * ((lane == (info.getFirst() + 1)) ? info.getOddRate() : 0.01));
            final List<Transfer> deal = new ArrayList<>(2);
            deal.add(Transfer.of(ticket, 1, player.getInventory(), null));
            if (win > 0) {
                deal.add(Transfer.give(Inventory.ADENA_ID, win, player.getInventory()));
            }

            final Refusal refusal = ItemTransfers.transfer(ItemProcessType.REWARD, deal, player, this);
            if (refusal != null) {
                player.getPort().emit(MessageShown.of(refusal.message()));
            } else {
                player.getPort().emit(Items.lost(ticket.getId(), 1));
                if (win > 0) {
                    player.getPort().emit(Items.earned(Inventory.ADENA_ID, win));
                }
            }

            openTalk(player, 0);
            return;
        } else if (command.equals("ViewHistory")) {
            if (!GeneralConfig.ALLOW_RACE) {
                openTalk(player, 0);
                return;
            }

            final StringBuilder sb = new StringBuilder();

            for (HistoryInfo info : MonsterRaceManager.getInstance().getRecentHistory(7)) {
                sb.append("<tr><td><font color=\"LEVEL\">")
                        .append(info.getRaceId())
                        .append("</font> th</td><td><font color=\"LEVEL\">")
                        .append(info.getFirst() + 1)
                        .append("</font> Lane </td><td><font color=\"LEVEL\">")
                        .append(info.getSecond() + 1)
                        .append("</font> Lane</td><td align=right><font color=00ffff>")
                        .append(String.format(Locale.ENGLISH, "%.2f", info.getOddRate()))
                        .append("</font> Times</td></tr>");
            }

            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, getHtmlPath(getId(), 9));
            html.replace("%infos%", sb.toString());
            html.replace("%objectId%", getObjectId());
            player.showHtml(html);
            player.sendPacket(ActionFailed.STATIC_PACKET);
        } else {
            super.onBypassFeedback(player, command);
        }
    }

    private boolean buyTicket(Player player) {
        final int priceId = RaceBets.priceOf(player);
        final int price = TICKET_PRICES[priceId - 1];
        final int lane = RaceBets.laneOf(player);
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.QUEST,
                List.of(
                        Transfer.take(Inventory.ADENA_ID, price, player.getInventory()),
                        Transfer.give(4443, 1, player.getInventory(), ticket -> {
                            ticket.setEnchantLevel(
                                    MonsterRaceManager.getInstance().getRaceNumber());
                            ticket.setCustomType1(lane);
                            ticket.setCustomType2(price / 100);
                        })),
                player,
                this);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            return false;
        }

        RaceBets.takeBlankTicket(player);
        final SystemMessage paid = new SystemMessage(SystemMessageId.S1_ADENA_DISAPPEARED);
        paid.addLong(price);
        player.sendPacket(paid);
        final SystemMessage msg = new SystemMessage(SystemMessageId.ACQUIRED_S1_S2);
        msg.addInt(MonsterRaceManager.getInstance().getRaceNumber());
        msg.addItemName(4443);
        player.sendPacket(msg);

        MonsterRaceManager.getInstance().setBetOnLane(lane, price);
        return true;
    }
}
