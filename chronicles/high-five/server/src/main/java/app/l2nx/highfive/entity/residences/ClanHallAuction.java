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
package app.l2nx.highfive.entity.residences;

import static app.l2nx.highfive.entity.itemcontainer.Inventory.ADENA_ID;
import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import com.github.f4b6a3.uuid.UuidCreator;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class ClanHallAuction {
    /** NPC auction length, also the extension when an auction ends without a bid. */
    public static final long AUCTION_LENGTH_MS = 7 * 24 * 3600000L;

    /** The run times the client dialog offers. */
    private static final Set<Duration> SALE_DURATIONS =
            Set.of(Duration.ofDays(1), Duration.ofDays(3), Duration.ofDays(7));

    private static final int MIN_CLAN_LEVEL = 2;

    private static final String NPC_SELLER_NAME = "NPC";
    private static final String NPC_SELLER_CLAN_NAME = "NPC Clan";

    private final int id;

    private static final int MAIL_RETRY_SECONDS = 60;

    private final UUID persistentId;

    private long endDate;

    /** Runs from the confirmation, not from the page that asks for it; {@code null} for a stored or an NPC sale. */
    private final Duration duration;

    private int highestBidderId = 0;

    private long highestBidderMaxBid = 0;

    private String itemName;

    /** {@code 0} for the NPC auction of a free hall. */
    private int sellerClanId = 0;

    private long currentBid = 0;

    private long startingBid = 0;

    // By clan id in bid order, the stored bids first, highest first: the bidder list shows them so.
    private final Int2ObjectLinkedOpenHashMap<Bidder> bidders = new Int2ObjectLinkedOpenHashMap<>();

    private ScheduledFuture<?> endTask;

    private boolean cancelled = false;

    @SingleWriter
    public static class Bidder {
        private final int clanId;

        private long bid;

        private long timeBid;

        public Bidder(int clanId, long bid, long timeBid) {
            this.clanId = clanId;
            this.bid = bid;
            this.timeBid = timeBid;
        }

        public int getClanId() {
            WorldPartition.assertOwner();
            return clanId;
        }

        public long getBid() {
            WorldPartition.assertOwner();
            return bid;
        }

        public void setBid(long bid) {
            WorldPartition.assertOwner();
            this.bid = bid;
        }

        public long getTimeBid() {
            WorldPartition.assertOwner();
            return timeBid;
        }

        public void setTimeBid(long timeBid) {
            WorldPartition.assertOwner();
            this.timeBid = timeBid;
        }

        /**
         * @return the leader of the bidding clan
         */
        public String getName() {
            WorldPartition.assertOwner();
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            return clan == null ? null : clan.getLeaderName();
        }

        public String getClanName() {
            WorldPartition.assertOwner();
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            return clan == null ? null : clan.getName();
        }
    }

    public class AutoEndTask implements Runnable {
        @Override
        public void run() {
            try {
                endAuction();
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    /** A stored sale, or a new one of the NPC; the bids come highest first. */
    public ClanHallAuction(ClanHallAuctionRow auction, List<ClanHallBid> bids) {
        id = auction.clanHallId();
        persistentId = AggregateIds.named(ClanHallAuctionAggregate.TYPE, id);
        currentBid = auction.currentBid();
        endDate = epochMillisOrZero(auction.endDate());
        sellerClanId = auction.sellerClanId();
        startingBid = auction.startingBid();
        duration = null;
        final ClanHallTemplate hall = ClanHallData.getInstance().getClanHall(id);
        itemName = hall == null ? null : hall.name();
        if (!bids.isEmpty()) {
            highestBidderId = bids.getFirst().clanId();
            highestBidderMaxBid = bids.getFirst().bid();
        }
        for (ClanHallBid row : bids) {
            bidders.put(row.clanId(), new Bidder(row.clanId(), row.bid(), epochMillisOrZero(row.timeBid())));
        }
        scheduleEnd();
    }

    ClanHallAuction(AuctionableHall hall, Duration duration, long startingBid) {
        id = hall.getId();
        persistentId = AggregateIds.named(ClanHallAuctionAggregate.TYPE, id);
        this.duration = duration;
        endDate = ClockBridge.wallMillis() + duration.toMillis();
        itemName = hall.getName();
        sellerClanId = hall.getOwnerId();
        this.startingBid = startingBid;
    }

    /**
     * @return the sale of the hall the player's clan owns, not stored before {@link #confirmAuction}; {@code null} when
     *     it is refused, which the player is told
     */
    public static ClanHallAuction prepare(Player player, Duration duration, long startingBid) {
        WorldPartition.assertOwner();
        if (!isAuthorized(player)) {
            return null;
        }

        final AuctionableHall hall = ClanHallTable.getInstance().getClanHallByOwner(player.getClan());
        if (hall == null) {
            player.sendPacket(SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL);
            return null;
        }

        if (!SALE_DURATIONS.contains(duration)) {
            player.sendMessage("Invalid auction duration!");
            return null;
        }

        if ((startingBid <= 0) || (startingBid > PlayerConfig.MAX_ADENA)) {
            player.sendMessage("Invalid bid!");
            return null;
        }

        return new ClanHallAuction(hall, duration, startingBid);
    }

    // At once when the end passed while the server was down: the loop takes a negative delay as none.
    private void scheduleEnd() {
        endTask = WorldPartition.loop()
                .schedule(new AutoEndTask(), endDate - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
    }

    // A clanless player has no privilege.
    private static boolean isAuthorized(Player player) {
        if (player.hasAccess(ClanAccess.HALL_AUCTION)) {
            return true;
        }

        player.sendPacket(SystemMessageId.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_PARTICIPATE_IN_AN_AUCTION);
        return false;
    }

    // A clan can lose its hall while the sale waits for the confirmation or runs.
    private boolean maySell(Player player) {
        if (!isAuthorized(player)) {
            return false;
        }

        final int ownerId =
                ClanHallTable.getInstance().getAuctionableHallById(id).getOwnerId();
        if ((sellerClanId != player.getClanId()) || (sellerClanId != ownerId)) {
            player.sendPacket(SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL);
            return false;
        }

        return true;
    }

    /** Every condition of a bid but the amount; the player is told why it is refused. */
    public boolean mayBid(Player player) {
        WorldPartition.assertOwner();
        if (!isAuthorized(player)) {
            return false;
        }

        final Clan clan = player.getClan();
        if (clan.getLevel() < MIN_CLAN_LEVEL) {
            player.sendPacket(
                    SystemMessageId
                            .ONLY_A_CLAN_LEADER_WHOSE_CLAN_IS_OF_LEVEL_2_OR_HIGHER_IS_ALLOWED_TO_PARTICIPATE_IN_A_CLAN_HALL_AUCTION);
            return false;
        }

        final int biddedAt = clan.getAuctionBiddedAt();
        if ((clan.getHideoutId() > 0) || ownsAuctionableHall(clan) || ((biddedAt > 0) && (biddedAt != id))) {
            player.sendPacket(
                    SystemMessageId
                            .SINCE_YOU_HAVE_ALREADY_SUBMITTED_A_BID_YOU_ARE_NOT_ALLOWED_TO_PARTICIPATE_IN_ANOTHER_AUCTION_AT_THIS_TIME);
            return false;
        }

        return true;
    }

    // Not the clan's hideout id: siegable halls share it, and it can be 0 for an owner.
    private static boolean ownsAuctionableHall(Clan clan) {
        return ClanHallTable.getInstance().getClanHallByOwner(clan) != null;
    }

    public ClanHallAuctionRow row() {
        WorldPartition.assertOwner();
        return ClanHallAuctionRow.builder()
                .clanHallId(id)
                .sellerClanId(sellerClanId)
                .startingBid(startingBid)
                .currentBid(currentBid)
                .endDate(instantOrNull(endDate))
                .build();
    }

    public List<ClanHallBid> bidRows() {
        WorldPartition.assertOwner();
        final List<ClanHallBid> rows = new ArrayList<>(bidders.size());
        for (Bidder bidder : bidders.values()) {
            rows.add(ClanHallBid.builder()
                    .clanId(bidder.clanId)
                    .bid(bidder.bid)
                    .timeBid(instantOrNull(bidder.timeBid))
                    .build());
        }
        return rows;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    /**
     * @return the item id of the auctioned clan hall, which is the clan hall id
     */
    public int getItemId() {
        WorldPartition.assertOwner();
        return id;
    }

    public long getEndDate() {
        WorldPartition.assertOwner();
        return endDate;
    }

    public int getHighestBidderId() {
        WorldPartition.assertOwner();
        return highestBidderId;
    }

    public long getHighestBidderMaxBid() {
        WorldPartition.assertOwner();
        return highestBidderMaxBid;
    }

    public String getItemName() {
        WorldPartition.assertOwner();
        return itemName;
    }

    public int getSellerClanId() {
        WorldPartition.assertOwner();
        return sellerClanId;
    }

    public long getCurrentBid() {
        WorldPartition.assertOwner();
        return currentBid;
    }

    public long getStartingBid() {
        WorldPartition.assertOwner();
        return startingBid;
    }

    public String getSellerName() {
        WorldPartition.assertOwner();
        final Clan seller = ClanTable.getInstance().getClan(sellerClanId);
        return seller == null ? NPC_SELLER_NAME : seller.getLeaderName();
    }

    public String getSellerClanName() {
        WorldPartition.assertOwner();
        final Clan seller = ClanTable.getInstance().getClan(sellerClanId);
        return seller == null ? NPC_SELLER_CLAN_NAME : seller.getName();
    }

    public List<Bidder> getBidders() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(bidders.values()));
    }

    /**
     * @return the bidder of the clan, {@code null} when the clan has not bid
     */
    public Bidder getBidder(int clanId) {
        WorldPartition.assertOwner();
        return bidders.get(clanId);
    }

    public int getBidderCount() {
        WorldPartition.assertOwner();
        return bidders.size();
    }

    /** One move: the adena taken from the clan warehouse and the stored bid commit together. */
    public void setBid(Player bidder, long bid) {
        WorldPartition.assertOwner();
        if (!mayBid(bidder)) {
            return;
        }

        if ((bid < startingBid) || (bid <= highestBidderMaxBid)) {
            bidder.sendPacket(SystemMessageId.YOUR_BID_PRICE_MUST_BE_HIGHER_THAN_THE_MINIMUM_PRICE_CURRENTLY_BEING_BID);
            return;
        }

        WorldPartition.writeBehind().move(() -> placeBid(bidder, bid));
    }

    // The recorded bid is what the clan has deposited, also after it was outbid: it owes the difference.
    private void placeBid(Player bidder, long bid) {
        final Clan clan = bidder.getClan();
        final Bidder recorded = bidders.get(bidder.getClanId());
        final long due = recorded == null ? bid : bid - recorded.bid;
        if (clan.getWarehouse().destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, due, bidder, bidder) == null) {
            bidder.sendPacket(SystemMessageId.THERE_IS_NOT_ENOUGH_ADENA_IN_THE_CLAN_HALL_WAREHOUSE);
            return;
        }

        recordBid(bidder, bid);
        clan.setAuctionBiddedAt(id);
    }

    /** {@code penalty} withholds 10%. */
    private void returnItem(Clan clan, long quantity, boolean penalty) {
        long amount = penalty ? withoutPenalty(quantity) : quantity;
        if (clan == null) {
            log.warn("Clan doesn't exist!");
            return;
        }

        final ItemContainer cwh = clan.getWarehouse();
        if (cwh == null) {
            log.warn("There has been a problem with {}'s clan warehouse!", clan.getName());
            return;
        }

        final long rest = amount - Math.min(amount, cwh.adenaRoom());
        if (rest > 0) {
            // The trace of the rest, should the server stop between this refund and its mail.
            log.info(
                    "Sale of clan hall {}: clan {} gets {} adena back into its warehouse and {} by mail to its leader",
                    id,
                    clan.getName(),
                    amount - rest,
                    rest);
            mailToTheLeader(clan, rest, refundKey(clan, quantity, penalty));
            amount -= rest;
        }

        if (amount <= 0) {
            return;
        }

        cwh.addItem(ItemProcessType.REFUND, ADENA_ID, amount, null, null);
    }

    private static long withoutPenalty(long bid) {
        return (long) (bid * 0.9);
    }

    // One key for one refund: a mail that is sent again after a failure comes once.
    private UUID refundKey(Clan clan, long quantity, boolean penalty) {
        return UuidCreator.getNameBasedSha1(
                persistentId, "refund " + endDate + " " + clan.getPersistentId() + " " + quantity + " " + penalty);
    }

    private void mailToTheLeader(Clan clan, long adena, UUID key) {
        IdManager.getInstance()
                .findId(clan.getLeaderId())
                .ifPresentOrElse(
                        leader -> sendOnceCommitted(
                                clan,
                                adena,
                                SystemMail.builder()
                                        .receiverId(leader)
                                        .type(MailType.SYSTEM)
                                        .subject("Clan hall auction")
                                        .body("The clan warehouse is full. This is the rest of the returned bid.")
                                        .items(List.of(NewItem.builder()
                                                .itemTemplateId(ADENA_ID)
                                                .count(adena)
                                                .build()))
                                        .idempotencyKey(key)
                                        .build()),
                        () -> logLost(clan, adena, "no leader"));
    }

    // Not before the refund is stored: a crash would bring the bid back next to its mail.
    private void sendOnceCommitted(Clan clan, long adena, SystemMail mail) {
        WorldPartition.loop()
                .execute(() -> WorldPartition.writeBehind().save(persistentId, CommitMode.SYNCHRONOUS, outcome -> {
                    switch (outcome) {
                        case SaveOutcome.Committed _ -> send(clan, adena, mail);
                        case SaveOutcome.Failed _ ->
                            WorldPartition.loop()
                                    .schedule(
                                            () -> sendOnceCommitted(clan, adena, mail),
                                            MAIL_RETRY_SECONDS,
                                            TimeUnit.SECONDS);
                    }
                }));
    }

    private static void send(Clan clan, long adena, SystemMail mail) {
        WorldMail.getInstance().sendSystem(mail, outcome -> {
            switch (outcome.result()) {
                case SENT -> {}
                case REFUSED -> logLost(clan, adena, outcome);
                case FAILED ->
                    WorldPartition.loop().schedule(() -> send(clan, adena, mail), MAIL_RETRY_SECONDS, TimeUnit.SECONDS);
            }
        });
    }

    private static void logLost(Clan clan, long adena, Object reason) {
        log.error("{} adena of a bid returned to clan {} are lost: {}", adena, clan.getName(), reason);
    }

    private void recordBid(Player bidder, long bid) {
        final long currentTime = ClockBridge.wallMillis();
        final int clanId = bidder.getClanId();
        WorldPartition.writeBehind().join(persistentId);

        final Bidder existing = bidders.get(clanId);
        if (existing == null) {
            final Clan outbid = ClanTable.getInstance().getClan(highestBidderId);
            final Player outbidLeader =
                    outbid == null ? null : outbid.getLeader().getPlayer();
            if (outbidLeader != null) {
                outbidLeader.sendMessage("You have been out bidded");
            }
        }

        highestBidderId = clanId;
        highestBidderMaxBid = bid;
        if (existing == null) {
            bidders.put(clanId, new Bidder(clanId, bid, currentTime));
        } else {
            existing.setBid(bid);
            existing.setTimeBid(currentTime);
        }

        bidder.sendPacket(SystemMessageId.YOUR_BID_HAS_BEEN_SUCCESSFULLY_PLACED);
    }

    private void removeBids() {
        try (Snapshot<Bidder> walk = ScratchBuffers.snapshot(bidders.values())) {
            for (Bidder b : walk) {
                final Clan clan = ClanTable.getInstance().getClan(b.clanId);
                if (clan == null) {
                    continue;
                }

                returnItem(clan, b.bid, true);
                clan.setAuctionBiddedAt(0);
            }
        }

        bidders.clear();
    }

    // The bidders did nothing wrong: every bid comes back in full.
    private void refundCancelledBids() {
        try (Snapshot<Bidder> walk = ScratchBuffers.snapshot(bidders.values())) {
            for (Bidder b : walk) {
                final Clan clan = ClanTable.getInstance().getClan(b.clanId);
                if (clan == null) {
                    continue;
                }

                returnItem(clan, b.bid, false);
                final MessageShown ended =
                        MessageShown.of(MessageKey.CLAN_HALL_AUCTION_ENDED, new MessageParam.Text(itemName));
                Audience.emit(ended, send -> clan.getOnlineMembers(0).forEach(member -> send.accept(member.getPort())));
                clan.setAuctionBiddedAt(0);
            }
        }

        bidders.clear();
    }

    private void deleteAuctionFromDB() {
        ClanHallAuctionManager.getInstance().removeAuction(this);
        WorldPartition.writeBehind().join(persistentId);
    }

    /** One move: the refunds, the sale's row and the new owner commit together. */
    public void endAuction() {
        WorldPartition.assertOwner();
        if (cancelled) {
            return;
        }

        WorldPartition.writeBehind().move(this::end);
    }

    private void end() {
        if (ClanHallTable.getInstance().loaded()) {
            // A clan owns one auctionable hall: a bidder that got one meanwhile loses, and the next bid wins.
            while ((highestBidderId != 0)
                    && ownsAuctionableHall(ClanTable.getInstance().getClan(highestBidderId))) {
                cancelBid(highestBidderId);
            }

            if ((highestBidderId == 0) && (sellerClanId == 0)) {
                endDate = ClockBridge.wallMillis() + AUCTION_LENGTH_MS;
                scheduleEnd();
                return;
            }

            if ((highestBidderId == 0) && (sellerClanId > 0)) {
                // An unsold hall stays with its seller; the stored row goes too, or the sale returns after a restart.
                deleteAuctionFromDB();
                return;
            }

            if (sellerClanId > 0) {
                final Clan seller = ClanTable.getInstance().getClan(sellerClanId);
                returnItem(seller, highestBidderMaxBid, true);
                returnItem(
                        seller,
                        ClanHallTable.getInstance().getAuctionableHallById(id).getLease(),
                        false);
                // The hall table tells only the new owner; a clan that still counts as an owner may not bid.
                if ((seller != null) && (seller.getHideoutId() == id)) {
                    seller.setHideoutId(0);
                }
            }

            deleteAuctionFromDB();
            final Clan clan = ClanTable.getInstance().getClan(highestBidderId);
            bidders.remove(highestBidderId);
            clan.setAuctionBiddedAt(0);
            removeBids();
            ClanHallTable.getInstance().setOwner(id, clan);
            final Player leader = clan.getLeader().getPlayer();
            if (leader != null) {
                leader.sendMessage("Congratulation you have won ClanHall!");
            }
        } else {
            endTask = WorldPartition.loop().schedule(new AutoEndTask(), 3000, TimeUnit.MILLISECONDS);
        }
    }

    public void cancelBid(Player player) {
        WorldPartition.assertOwner();
        if (!isAuthorized(player)) {
            return;
        }

        final Bidder own = bidders.get(player.getClanId());
        if ((own != null) && !player.getClan().getWarehouse().hasRoomForAdena(withoutPenalty(own.getBid()))) {
            player.sendMessage("The clan warehouse cannot hold that much adena.");
            return;
        }

        cancelBid(player.getClanId());
        player.sendPacket(SystemMessageId.YOU_HAVE_CANCELED_YOUR_BID);
    }

    /** Asks no privilege: a dissolved clan takes its bid back. */
    public void cancelBid(int bidder) {
        WorldPartition.assertOwner();
        final Bidder cancelledBid = bidders.get(bidder);
        if (cancelledBid == null) {
            return;
        }

        WorldPartition.writeBehind().move(() -> {
            bidders.remove(bidder);
            WorldPartition.writeBehind().join(persistentId);

            final Clan clan = ClanTable.getInstance().getClan(bidder);
            returnItem(clan, cancelledBid.bid, true);
            if (clan != null) {
                clan.setAuctionBiddedAt(0);
            }
        });

        highestBidderId = 0;
        highestBidderMaxBid = 0;
        for (Bidder remaining : bidders.values()) {
            if (remaining.bid > highestBidderMaxBid) {
                highestBidderId = remaining.clanId;
                highestBidderMaxBid = remaining.bid;
            }
        }
    }

    public void cancelAuction(Player player) {
        WorldPartition.assertOwner();
        if (!maySell(player)) {
            return;
        }

        stopEnd();
        WorldPartition.writeBehind().move(() -> {
            deleteAuctionFromDB();
            removeBids();
        });
        player.sendMessage("Your auction has been canceled");
    }

    private void stopEnd() {
        cancelled = true;
        if (endTask != null) {
            endTask.cancel(false);
        }
    }

    /**
     * For a hall freed or given away outside this sale: every bidder gets its bid back in full and is told the auction
     * ended.
     */
    public void cancelWithFullRefunds() {
        WorldPartition.assertOwner();
        stopEnd();
        WorldPartition.writeBehind().move(() -> {
            deleteAuctionFromDB();
            refundCancelledBids();
        });
    }

    /**
     * Puts the hall on sale in the move that takes the deposit, the hall's lease, from the seller's clan warehouse; a
     * sold hall returns it with the price, a cancelled or unsold sale keeps it.
     */
    public void confirmAuction(Player player) {
        WorldPartition.assertOwner();
        if (!maySell(player)) {
            return;
        }

        final ClanHallAuctionManager manager = ClanHallAuctionManager.getInstance();
        if (manager.getAuction(id) != null) {
            player.sendMessage("Invalid auction");
            return;
        }

        final long deposit =
                ClanHallTable.getInstance().getAuctionableHallById(id).getLease();
        WorldPartition.writeBehind().move(() -> {
            // The data may set no lease; a warehouse refuses to take zero.
            if ((deposit > 0)
                    && player.getClan()
                                    .getWarehouse()
                                    .destroyItemByItemId(ItemProcessType.FEE, ADENA_ID, deposit, null, null)
                            == null) {
                player.sendPacket(SystemMessageId.THERE_IS_NOT_ENOUGH_ADENA_IN_THE_CLAN_HALL_WAREHOUSE);
                return;
            }

            endDate = ClockBridge.wallMillis() + duration.toMillis();
            manager.addAuction(this);
            scheduleEnd();
        });
    }
}
