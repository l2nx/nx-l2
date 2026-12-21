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
package app.l2nx.highfive.managers;

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.UpsertPartWriter;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class ClanHallAuctionManager {
    private static ClanHallAuctionManager instance;

    private final List<ClanHallAuction> auctions = new ArrayList<>();

    /** Halls whose sale has an aggregate; it stays registered while the hall is not on sale. */
    private final IntSet registered = new IntOpenHashSet();

    private final ClanHallAuctionRepository auctionRepository;

    public ClanHallAuctionManager(ClanHallAuctionRepository auctionRepository) {
        this.auctionRepository = auctionRepository;
        instance = this;
    }

    /** The rows read are the first saved-rows of each hall's aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        try {
            for (int id : auctionRepository.findAllIds()) {
                final Optional<ClanHallAuctionRow> auction = auctionRepository.find(id);
                if (auction.isEmpty()) {
                    continue;
                }
                final List<ClanHallBid> bids = auctionRepository.findBids(id);
                register(id, List.of(auction.get()), bids);
                auctions.add(new ClanHallAuction(auction.get(), bids));
            }

            log.info("Loaded {} auction(s)", auctions.size());
        } catch (DataAccessException e) {
            log.warn("Exception: AuctionManager.load(): {}", e.getMessage(), e);
        }
    }

    public List<ClanHallAuction> getAuctions() {
        WorldPartition.assertOwner();
        return List.copyOf(auctions);
    }

    public void addAuction(ClanHallAuction auction) {
        WorldPartition.assertOwner();
        register(auction.getId(), List.of(), List.of());
        auctions.add(auction);
        WorldPartition.writeBehind().join(AggregateIds.named(ClanHallAuctionAggregate.TYPE, auction.getId()));
    }

    public void removeAuction(ClanHallAuction auction) {
        WorldPartition.assertOwner();
        auctions.remove(auction);
    }

    public ClanHallAuction getAuction(int auctionId) {
        WorldPartition.assertOwner();
        final int index = getAuctionIndex(auctionId);
        if (index >= 0) {
            return auctions.get(index);
        }

        return null;
    }

    public int getAuctionIndex(int auctionId) {
        WorldPartition.assertOwner();
        ClanHallAuction auction;
        for (int i = 0; i < auctions.size(); i++) {
            auction = auctions.get(i);
            if ((auction != null) && (auction.getId() == auctionId)) {
                return i;
            }
        }

        return -1;
    }

    /** The hall became free: a sale still running, its last owner's, ends with full refunds. */
    public void initNPC(int id) {
        WorldPartition.assertOwner();
        final ClanHallAuction running = getAuction(id);
        if (running != null) {
            running.cancelWithFullRefunds();
        }

        final ClanHallTemplate hall = ClanHallData.getInstance().getClanHall(id);
        if ((hall == null) || (hall.auctionStartingBid() == null)) {
            log.warn("Clan Hall auction not found for Id :{}", id);
            return;
        }

        addAuction(new ClanHallAuction(
                ClanHallAuctionRow.builder()
                        .clanHallId(id)
                        .startingBid(hall.auctionStartingBid())
                        .endDate(instantOrNull(ClockBridge.wallMillis() + ClanHallAuction.AUCTION_LENGTH_MS))
                        .build(),
                List.of()));
        log.info("Created auction for ClanHall: {}", id);
    }

    public List<ClanHallAuctionRow> auctionRows(int clanHallId) {
        WorldPartition.assertOwner();
        return saleOf(clanHallId).map(ClanHallAuction::row).stream().toList();
    }

    public List<ClanHallBid> bidRows(int clanHallId) {
        WorldPartition.assertOwner();
        return saleOf(clanHallId).map(ClanHallAuction::bidRows).orElse(List.of());
    }

    private Optional<ClanHallAuction> saleOf(int clanHallId) {
        return auctions.stream()
                .filter(auction -> auction.getId() == clanHallId)
                .findFirst();
    }

    private void register(int clanHallId, List<ClanHallAuctionRow> stored, List<ClanHallBid> storedBids) {
        if (!registered.add(clanHallId)) {
            return;
        }
        WorldPartition.writeBehind()
                .register(new ClanHallAuctionAggregate(
                        AggregateIds.named(ClanHallAuctionAggregate.TYPE, clanHallId),
                        List.of(
                                AggregatePart.keyed(
                                        "clan_hall_auctions",
                                        stored,
                                        () -> auctionRows(clanHallId),
                                        ClanHallAuctionRow::clanHallId,
                                        UpsertPartWriter.<ClanHallAuctionRow>builder()
                                                .upsert(auctionRepository::save)
                                                .delete(row -> auctionRepository.delete(row.clanHallId()))
                                                .build(),
                                        () -> auctionRepository.find(clanHallId).stream()
                                                .toList()),
                                AggregatePart.keyed(
                                        "clan_hall_auction_bids",
                                        storedBids,
                                        () -> bidRows(clanHallId),
                                        ClanHallBid::clanId,
                                        UpsertPartWriter.<ClanHallBid>builder()
                                                .upsert(bid -> auctionRepository.saveBid(clanHallId, bid))
                                                .delete(bid -> auctionRepository.deleteBid(clanHallId, bid.clanId()))
                                                .build(),
                                        () -> auctionRepository.findBids(clanHallId)))));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static ClanHallAuctionManager getInstance() {
        WorldPartition.assertOwner();
        final ClanHallAuctionManager current = instance;
        if (current == null) {
            throw new IllegalStateException("ClanHallAuctionManager is used before the Spring context created it.");
        }
        return current;
    }
}
