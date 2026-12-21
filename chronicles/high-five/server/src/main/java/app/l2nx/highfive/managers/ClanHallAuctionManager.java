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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.partition.LinkedRecord;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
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
    private static final String AUCTION = "clan hall auction";
    private static final String BID = "clan hall bid";

    private static ClanHallAuctionManager instance;

    private final List<ClanHallAuction> auctions = new ArrayList<>();

    private final ClanHallAuctionRepository auctionRepository;

    public ClanHallAuctionManager(ClanHallAuctionRepository auctionRepository) {
        this.auctionRepository = auctionRepository;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        try {
            for (int id : auctionRepository.findAllIds()) {
                auctions.add(new ClanHallAuction(id));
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
        auctions.add(auction);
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

    public void initNPC(int id) {
        WorldPartition.assertOwner();
        final ClanHallTemplate hall = ClanHallData.getInstance().getClanHall(id);
        if ((hall == null) || (hall.auctionStartingBid() == null)) {
            log.warn("Clan Hall auction not found for Id :{}", id);
            return;
        }

        try {
            auctionRepository.create(ClanHallAuctionRow.builder()
                    .clanHallId(id)
                    .startingBid(hall.auctionStartingBid())
                    .endDate(instantOrNull(ClockBridge.wallMillis() + ClanHallAuction.AUCTION_LENGTH_MS))
                    .build());
            auctions.add(new ClanHallAuction(id));
            log.info("Created auction for ClanHall: {}", id);
        } catch (DataAccessException e) {
            log.error("Exception: Auction.initNPC(): {}", e.getMessage(), e);
        }
    }

    public Optional<ClanHallAuctionRow> findAuction(int clanHallId) {
        WorldPartition.assertOwner();
        try {
            return auctionRepository.find(clanHallId);
        } catch (DataAccessException e) {
            log.warn("Exception: Auction.load(): {}", e.getMessage(), e);
            return Optional.empty();
        }
    }

    /**
     * A new sale replaces whatever row of the hall is stored: a canceled sale whose delete still waits for its linked
     * save is the same record, so the delete and the new row are written as one.
     */
    public void saveAuction(ClanHallAuctionRow auction) {
        WorldPartition.assertOwner();
        LinkedRecord.write(AUCTION, auction.clanHallId(), () -> {
            auctionRepository.delete(auction.clanHallId());
            auctionRepository.create(auction);
        });
    }

    public void saveAuctionEndDate(int clanHallId, long endDate) {
        WorldPartition.assertOwner();
        LinkedRecord.write(
                "clan hall auction end",
                clanHallId,
                () -> auctionRepository.updateEndDate(clanHallId, instantOrNull(endDate)));
    }

    /** The sale's bids go with it; inside a move it commits with the refunds. */
    public void deleteAuction(int clanHallId) {
        WorldPartition.assertOwner();
        LinkedRecord.write(AUCTION, clanHallId, () -> auctionRepository.delete(clanHallId));
    }

    /**
     * @return the bids, the highest first
     */
    public List<ClanHallBid> findBids(int clanHallId) {
        WorldPartition.assertOwner();
        try {
            return auctionRepository.findBids(clanHallId);
        } catch (DataAccessException e) {
            log.warn("Exception: Auction.loadBid(): {}", e.getMessage(), e);
            return List.of();
        }
    }

    /** A bid holds the clan warehouse's adena: inside a move it commits with the warehouse. */
    public void saveBid(int clanHallId, ClanHallBid bid) {
        WorldPartition.assertOwner();
        LinkedRecord.write(BID, List.of(clanHallId, bid.clanId()), () -> auctionRepository.saveBid(clanHallId, bid));
    }

    public void deleteBid(int clanHallId, int clanId) {
        WorldPartition.assertOwner();
        LinkedRecord.write(BID, List.of(clanHallId, clanId), () -> auctionRepository.deleteBid(clanHallId, clanId));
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
