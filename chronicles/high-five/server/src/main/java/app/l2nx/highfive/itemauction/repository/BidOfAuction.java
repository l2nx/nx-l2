/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.auction.model;

import lombok.Builder;

/** A bid row with the auction it is placed on: the bids of an auctioneer span its auctions. */
@Builder(toBuilder = true)
public record BidOfAuction(int auctionId, ItemAuctionBidRow bid) {
    public Key key() {
        return Key.builder().auctionId(auctionId).characterId(bid.characterId()).build();
    }

    @Builder(toBuilder = true)
    public record Key(int auctionId, int characterId) {}
}
