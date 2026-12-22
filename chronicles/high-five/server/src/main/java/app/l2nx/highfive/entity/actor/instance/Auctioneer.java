/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.entity.residences.ClanHallAuction.Bidder;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.math.NumberUtils;

@Slf4j
@SingleWriter
public class Auctioneer extends Npc {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE_FORMAT_SHORT = DateTimeFormatter.ofPattern("yy/MM/dd");

    private static final int COND_ALL_FALSE = 0;
    private static final int COND_BUSY_BECAUSE_OF_SIEGE = 1;
    private static final int COND_REGULAR = 3;

    /** The commands that spend, return or risk the money of the clan, with the pages that lead to them. */
    private static final Set<String> CLAN_COMMANDS = Set.of(
            "auction",
            "confirmauction",
            "bid",
            "bid1",
            "cancelbid",
            "docancelbid",
            "rebid",
            "sale",
            "sale2",
            "cancelauction",
            "docancelauction");

    private final Int2ObjectOpenHashMap<ClanHallAuction> pendingAuctions = new Int2ObjectOpenHashMap<>();

    public Auctioneer(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Auctioneer);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        final int condition = validateCondition();
        if (condition <= COND_ALL_FALSE) {
            player.sendMessage("Wrong conditions.");
            return;
        } else if (condition == COND_BUSY_BECAUSE_OF_SIEGE) {
            final String filename = "data/html/auction/auction-busy.htm";
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, filename);
            html.replace("%objectId%", String.valueOf(getObjectId()));
            DialogWindows.show(player, html);
            return;
        } else if (condition == COND_REGULAR) {
            final StringTokenizer st = new StringTokenizer(command, " ");
            final String actualCommand = st.nextToken();

            String val = null;
            if (st.countTokens() >= 1) {
                val = st.nextToken();
            }

            final Clan clan = player.getClan();
            if (CLAN_COMMANDS.contains(actualCommand.toLowerCase(Locale.ROOT))
                    && ((clan == null) || !player.hasAccess(ClanAccess.HALL_AUCTION))) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, "data/html/auction/not_authorized.htm");
                DialogWindows.show(player, html);
                return;
            }

            if (actualCommand.equalsIgnoreCase("auction")) {
                final ClanHallAuction a =
                        ClanHallAuction.prepare(player, Duration.ofDays(NumberUtils.toInt(val)), typedAmount(st));
                if (a == null) {
                    return;
                }

                pendingAuctions.put(a.getId(), a);

                final String filename = "data/html/auction/AgitSale3.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%x%", val);
                html.replace(
                        "%AGIT_AUCTION_END%",
                        Instant.ofEpochMilli(a.getEndDate())
                                .atZone(ClockBridge.wallClock().getZone())
                                .format(DATE_FORMAT));
                html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(a.getStartingBid()));
                html.replace("%AGIT_AUCTION_MIN%", String.valueOf(a.getStartingBid()));
                html.replace(
                        "%AGIT_AUCTION_DESC%",
                        ClanHallTable.getInstance()
                                .getAuctionableHallById(a.getItemId())
                                .getDesc());
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_sale2");
                html.replace("%objectId%", String.valueOf((getObjectId())));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("confirmAuction")) {
                final ClanHallAuction a = pendingAuctions.remove(clan.getHideoutId());
                if (a == null) {
                    player.sendMessage("Invalid auction");
                } else {
                    a.confirmAuction(player);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("bidding")) {
                if (val == null) {
                    return;
                }

                try {
                    final int auctionId = Integer.parseInt(val);

                    final String filename = "data/html/auction/AgitAuctionInfo.htm";
                    final ClanHallAuction a =
                            ClanHallAuctionManager.getInstance().getAuction(auctionId);

                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, filename);
                    if (a != null) {
                        html.replace("%AGIT_NAME%", a.getItemName());
                        html.replace("%OWNER_PLEDGE_NAME%", a.getSellerClanName());
                        html.replace("%OWNER_PLEDGE_MASTER%", a.getSellerName());
                        html.replace(
                                "%AGIT_SIZE%",
                                String.valueOf(ClanHallTable.getInstance()
                                                .getAuctionableHallById(a.getItemId())
                                                .getGrade()
                                        * 10));
                        html.replace(
                                "%AGIT_LEASE%",
                                String.valueOf(ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLease()));
                        html.replace(
                                "%AGIT_LOCATION%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLocation());
                        html.replace(
                                "%AGIT_AUCTION_END%",
                                Instant.ofEpochMilli(a.getEndDate())
                                        .atZone(ClockBridge.wallClock().getZone())
                                        .format(DATE_FORMAT));
                        html.replace(
                                "%AGIT_AUCTION_REMAIN%",
                                ((a.getEndDate() - ClockBridge.wallMillis()) / 3600000) + " hours "
                                        + (((a.getEndDate() - ClockBridge.wallMillis()) / 60000) % 60) + " minutes");
                        html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(a.getStartingBid()));
                        html.replace("%AGIT_AUCTION_COUNT%", String.valueOf(a.getBidderCount()));
                        html.replace(
                                "%AGIT_AUCTION_DESC%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getDesc());
                        html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_list");
                        html.replace("%AGIT_LINK_BIDLIST%", "bypass -h npc_" + getObjectId() + "_bidlist " + a.getId());
                        html.replace("%AGIT_LINK_RE%", "bypass -h npc_" + getObjectId() + "_bid1 " + a.getId());
                    } else {
                        log.warn("Auctioneer Auction null for AuctionId : {}", auctionId);
                    }

                    DialogWindows.show(player, html);
                } catch (Exception e) {
                    player.sendMessage("Invalid auction!");
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("bid")) {
                final ClanHallAuction a = ClanHallAuctionManager.getInstance().getAuction(NumberUtils.toInt(val));
                if (a == null) {
                    player.sendMessage("Invalid auction!");
                } else {
                    a.setBid(player, Math.min(typedAmount(st), PlayerConfig.MAX_ADENA));
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("bid1")) {
                final ClanHallAuction a = ClanHallAuctionManager.getInstance().getAuction(NumberUtils.toInt(val));
                if (a == null) {
                    player.sendMessage("Invalid auction!");
                    return;
                }

                if (!a.mayBid(player)) {
                    return;
                }

                long minimumBid = a.getHighestBidderMaxBid();
                if (minimumBid == 0) {
                    minimumBid = a.getStartingBid();
                }

                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, "data/html/auction/AgitBid1.htm");
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_bidding " + val);
                html.replace(
                        "%PLEDGE_ADENA%", String.valueOf(clan.getWarehouse().getAdena()));
                html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(minimumBid));
                html.replace("npc_%objectId%_bid", "npc_" + getObjectId() + "_bid " + val);
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("list")) {
                final List<ClanHallAuction> auctions =
                        ClanHallAuctionManager.getInstance().getAuctions();
                // Page size cap: larger pages crash the client.
                int limit = 15;
                int i = 1;
                final int npage = Math.ceilDiv(auctions.size(), limit);

                final int page = NumberUtils.toInt(val, 1);
                final int start = (limit * (page - 1)) + 1;
                limit *= page;

                final StringBuilder items = new StringBuilder();
                items.append("<table width=280 border=0><tr>");
                for (int j = 1; j <= npage; j++) {
                    items.append("<td><center><a action=\"bypass -h npc_");
                    items.append(getObjectId());
                    items.append("_list ");
                    items.append(j);
                    items.append("\"> Page ");
                    items.append(j);
                    items.append(" </a></center></td>");
                }

                items.append("</tr></table>");
                items.append("<table width=280 border=0>");

                for (ClanHallAuction a : auctions) {
                    if (a == null) {
                        continue;
                    }

                    if (i > limit) {
                        break;
                    } else if (i < start) {
                        i++;
                        continue;
                    } else {
                        i++;
                    }

                    items.append("<tr>");
                    items.append("<td>");
                    items.append(ClanHallTable.getInstance()
                            .getAuctionableHallById(a.getItemId())
                            .getLocation());
                    items.append("</td>");
                    items.append("<td><a action=\"bypass -h npc_");
                    items.append(getObjectId());
                    items.append("_bidding ");
                    items.append(a.getId());
                    items.append("\">");
                    items.append(a.getItemName());
                    items.append("</a></td>");
                    items.append("<td>"
                            + Instant.ofEpochMilli(a.getEndDate())
                                    .atZone(ClockBridge.wallClock().getZone())
                                    .format(DATE_FORMAT_SHORT));
                    items.append("</td>");
                    items.append("<td>");
                    items.append(a.getStartingBid());
                    items.append("</td>");
                    items.append("</tr>");
                }

                items.append("</table>");
                final String filename = "data/html/auction/AgitAuctionList.htm";

                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_start");
                html.replace("%itemsField%", items.toString());
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("bidlist")) {
                final int ownBidAt = clan == null ? 0 : clan.getAuctionBiddedAt();
                final ClanHallAuction a = findSale(player, NumberUtils.toInt(val, ownBidAt));
                if (a == null) {
                    return;
                }

                String biders = "";
                final List<Bidder> bidders = a.getBidders();
                final Calendar timeBid = ClockBridge.calendar();
                for (Bidder b : bidders) {
                    timeBid.setTimeInMillis(b.getTimeBid());
                    biders += "<tr><td>" + Objects.toString(b.getClanName(), "") + "</td><td>"
                            + Objects.toString(b.getName(), "") + "</td><td>"
                            + timeBid.get(Calendar.YEAR) + "/"
                            + (timeBid.get(Calendar.MONTH) + 1) + "/"
                            + timeBid.get(Calendar.DATE) + "</td><td>" + b.getBid() + "</td></tr>";
                }

                final String filename = "data/html/auction/AgitBidderList.htm";

                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%AGIT_LIST%", biders);
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_selectedItems");
                html.replace("%x%", val);
                html.replace("%objectId%", String.valueOf(getObjectId()));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("selectedItems")) {
                if ((clan != null) && (clan.getHideoutId() == 0) && (clan.getAuctionBiddedAt() > 0)) {
                    final String filename = "data/html/auction/AgitBidInfo.htm";
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, filename);
                    final ClanHallAuction a =
                            ClanHallAuctionManager.getInstance().getAuction(clan.getAuctionBiddedAt());
                    if (a != null) {
                        html.replace("%AGIT_NAME%", a.getItemName());
                        html.replace("%OWNER_PLEDGE_NAME%", a.getSellerClanName());
                        html.replace("%OWNER_PLEDGE_MASTER%", a.getSellerName());
                        html.replace(
                                "%AGIT_SIZE%",
                                String.valueOf(ClanHallTable.getInstance()
                                                .getAuctionableHallById(a.getItemId())
                                                .getGrade()
                                        * 10));
                        html.replace(
                                "%AGIT_LEASE%",
                                String.valueOf(ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLease()));
                        html.replace(
                                "%AGIT_LOCATION%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLocation());
                        html.replace(
                                "%AGIT_AUCTION_END%",
                                Instant.ofEpochMilli(a.getEndDate())
                                        .atZone(ClockBridge.wallClock().getZone())
                                        .format(DATE_FORMAT));
                        html.replace(
                                "%AGIT_AUCTION_REMAIN%",
                                ((a.getEndDate() - ClockBridge.wallMillis()) / 3600000) + " hours "
                                        + (((a.getEndDate() - ClockBridge.wallMillis()) / 60000) % 60) + " minutes");
                        html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(a.getStartingBid()));
                        html.replace(
                                "%AGIT_AUCTION_MYBID%",
                                String.valueOf(a.getBidder(player.getClanId()).getBid()));
                        html.replace(
                                "%AGIT_AUCTION_DESC%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getDesc());
                        html.replace("%objectId%", String.valueOf(getObjectId()));
                        html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_start");
                    } else {
                        log.warn("Auctioneer Auction null for AuctionBiddedAt : {}", clan.getAuctionBiddedAt());
                    }

                    DialogWindows.show(player, html);
                    return;
                } else if ((clan != null)
                        && (ClanHallAuctionManager.getInstance().getAuction(clan.getHideoutId()) != null)) {
                    final String filename = "data/html/auction/AgitSaleInfo.htm";
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, filename);
                    final ClanHallAuction a =
                            ClanHallAuctionManager.getInstance().getAuction(clan.getHideoutId());
                    if (a != null) {
                        html.replace("%AGIT_NAME%", a.getItemName());
                        html.replace("%AGIT_OWNER_PLEDGE_NAME%", a.getSellerClanName());
                        html.replace("%OWNER_PLEDGE_MASTER%", a.getSellerName());
                        html.replace(
                                "%AGIT_SIZE%",
                                String.valueOf(ClanHallTable.getInstance()
                                                .getAuctionableHallById(a.getItemId())
                                                .getGrade()
                                        * 10));
                        html.replace(
                                "%AGIT_LEASE%",
                                String.valueOf(ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLease()));
                        html.replace(
                                "%AGIT_LOCATION%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getLocation());
                        html.replace(
                                "%AGIT_AUCTION_END%",
                                Instant.ofEpochMilli(a.getEndDate())
                                        .atZone(ClockBridge.wallClock().getZone())
                                        .format(DATE_FORMAT));
                        html.replace(
                                "%AGIT_AUCTION_REMAIN%",
                                ((a.getEndDate() - ClockBridge.wallMillis()) / 3600000) + " hours "
                                        + (((a.getEndDate() - ClockBridge.wallMillis()) / 60000) % 60) + " minutes");
                        html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(a.getStartingBid()));
                        html.replace("%AGIT_AUCTION_BIDCOUNT%", String.valueOf(a.getBidderCount()));
                        html.replace(
                                "%AGIT_AUCTION_DESC%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(a.getItemId())
                                        .getDesc());
                        html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_start");
                        html.replace("%id%", String.valueOf(a.getId()));
                        html.replace("%objectId%", String.valueOf(getObjectId()));
                    } else {
                        log.warn("Auctioneer Auction null for getHideoutId : {}", clan.getHideoutId());
                    }

                    DialogWindows.show(player, html);
                    return;
                } else if ((clan != null) && (clan.getHideoutId() != 0)) {
                    final int itemId = clan.getHideoutId();
                    final String filename = "data/html/auction/AgitInfo.htm";
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, filename);
                    if (ClanHallTable.getInstance().getAuctionableHallById(itemId) != null) {
                        html.replace(
                                "%AGIT_NAME%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(itemId)
                                        .getName());
                        html.replace("%AGIT_OWNER_PLEDGE_NAME%", clan.getName());
                        html.replace("%OWNER_PLEDGE_MASTER%", clan.getLeaderName());
                        html.replace(
                                "%AGIT_SIZE%",
                                String.valueOf(ClanHallTable.getInstance()
                                                .getAuctionableHallById(itemId)
                                                .getGrade()
                                        * 10));
                        html.replace(
                                "%AGIT_LEASE%",
                                String.valueOf(ClanHallTable.getInstance()
                                        .getAuctionableHallById(itemId)
                                        .getLease()));
                        html.replace(
                                "%AGIT_LOCATION%",
                                ClanHallTable.getInstance()
                                        .getAuctionableHallById(itemId)
                                        .getLocation());
                        html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_start");
                        html.replace("%objectId%", String.valueOf(getObjectId()));
                    } else {
                        log.warn("Clan Hall ID NULL : {} Can be caused by concurent write in ClanHallManager", itemId);
                    }

                    DialogWindows.show(player, html);
                    return;
                } else if ((clan != null) && (clan.getHideoutId() == 0)) {
                    player.sendPacket(SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR);
                    return;
                } else if (clan == null) {
                    player.sendPacket(SystemMessageId.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_PARTICIPATE_IN_AN_AUCTION);
                    return;
                }
            } else if (actualCommand.equalsIgnoreCase("cancelBid")) {
                final ClanHallAuction a = findSale(player, clan.getAuctionBiddedAt());
                if (a == null) {
                    return;
                }

                final long bid = a.getBidder(player.getClanId()).getBid();
                final String filename = "data/html/auction/AgitBidCancel.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%AGIT_BID%", String.valueOf(bid));
                html.replace("%AGIT_BID_REMAIN%", String.valueOf((long) (bid * 0.9)));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_selectedItems");
                html.replace("%objectId%", String.valueOf(getObjectId()));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("doCancelBid")) {
                final ClanHallAuction a = findSale(player, clan.getAuctionBiddedAt());
                if (a != null) {
                    a.cancelBid(player);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("cancelAuction")) {
                final ClanHallAuction a = findSale(player, clan.getHideoutId());
                if (a == null) {
                    return;
                }

                final String filename = "data/html/auction/AgitSaleCancel.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace(
                        "%AGIT_DEPOSIT%",
                        String.valueOf(ClanHallTable.getInstance()
                                .getAuctionableHallById(a.getItemId())
                                .getLease()));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_selectedItems");
                html.replace("%objectId%", String.valueOf(getObjectId()));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("doCancelAuction")) {
                final ClanHallAuction a = findSale(player, clan.getHideoutId());
                if (a != null) {
                    a.cancelAuction(player);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("sale2")) {
                final AuctionableHall hall = findOwnHall(player);
                if (hall == null) {
                    return;
                }

                final String filename = "data/html/auction/AgitSale2.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%AGIT_LAST_PRICE%", String.valueOf(hall.getLease()));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_sale");
                html.replace("%objectId%", String.valueOf(getObjectId()));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("sale")) {
                final AuctionableHall hall = findOwnHall(player);
                if (hall == null) {
                    return;
                }

                final String filename = "data/html/auction/AgitSale1.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace("%AGIT_DEPOSIT%", String.valueOf(hall.getLease()));
                html.replace(
                        "%AGIT_PLEDGE_ADENA%",
                        String.valueOf(clan.getWarehouse().getAdena()));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_selectedItems");
                html.replace("%objectId%", String.valueOf(getObjectId()));
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("rebid")) {
                final ClanHallAuction a = findSale(player, clan.getAuctionBiddedAt());
                if (a == null) {
                    return;
                }

                final String filename = "data/html/auction/AgitBid2.htm";
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, filename);
                html.replace(
                        "%AGIT_AUCTION_BID%",
                        String.valueOf(a.getBidder(player.getClanId()).getBid()));
                html.replace("%AGIT_AUCTION_MINBID%", String.valueOf(a.getStartingBid()));
                html.replace(
                        "%AGIT_AUCTION_END%",
                        Instant.ofEpochMilli(a.getEndDate())
                                .atZone(ClockBridge.wallClock().getZone())
                                .format(DATE_FORMAT));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_selectedItems");
                html.replace("npc_%objectId%_bid1", "npc_" + getObjectId() + "_bid1 " + a.getId());
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("location")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, "data/html/auction/location.htm");
                html.replace("%location%", MapRegionData.getInstance().getClosestTownName(player));
                html.replace("%LOCATION%", getPictureName(player));
                html.replace("%AGIT_LINK_BACK%", "bypass -h npc_" + getObjectId() + "_start");
                DialogWindows.show(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("start")) {
                showChatWindow(player);
                return;
            }
        }

        super.onBypassFeedback(player, command);
    }

    // Text that is no number counts as 0, which no sale and no bid accepts.
    private static long typedAmount(StringTokenizer st) {
        return st.hasMoreTokens() ? NumberUtils.toLong(st.nextToken()) : 0;
    }

    private static ClanHallAuction findSale(Player player, int hallId) {
        final ClanHallAuction sale = ClanHallAuctionManager.getInstance().getAuction(hallId);
        if (sale == null) {
            player.sendPacket(SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR);
        }

        return sale;
    }

    private static AuctionableHall findOwnHall(Player player) {
        final AuctionableHall hall = ClanHallTable.getInstance().getClanHallByOwner(player.getClan());
        if (hall == null) {
            player.sendPacket(SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL);
        }

        return hall;
    }

    @Override
    public void showChatWindow(Player player) {
        WorldPartition.assertOwner();
        String filename;

        final int condition = validateCondition();
        if (condition == COND_BUSY_BECAUSE_OF_SIEGE) {
            filename = "data/html/auction/auction-busy.htm";
        } else {
            filename = "data/html/auction/auction.htm";
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, filename);
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%npcId%", String.valueOf(getId()));
        html.replace("%npcname%", getName());
        DialogWindows.show(player, html);
    }

    private int validateCondition() {
        if ((getCastle() != null) && (getCastle().getResidenceId() > 0)) {
            if (getCastle().getSiege().isInProgress()) {
                return COND_BUSY_BECAUSE_OF_SIEGE;
            }

            return COND_REGULAR;
        }

        return COND_ALL_FALSE;
    }

    private String getPictureName(Player plyr) {
        final int nearestTownId = MapRegionData.getInstance().getMapRegionLocId(plyr);
        String nearestTown;

        switch (nearestTownId) {
            case 911: {
                nearestTown = "GLUDIN";
                break;
            }
            case 912: {
                nearestTown = "GLUDIO";
                break;
            }
            case 916: {
                nearestTown = "DION";
                break;
            }
            case 918: {
                nearestTown = "GIRAN";
                break;
            }
            case 1537: {
                nearestTown = "RUNE";
                break;
            }
            case 1538: {
                nearestTown = "GODARD";
                break;
            }
            case 1714: {
                nearestTown = "SCHUTTGART";
                break;
            }
            default: {
                nearestTown = "ADEN";
                break;
            }
        }

        return nearestTown;
    }
}
