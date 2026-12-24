/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.itemauction.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.item.auction.ItemAuction;
import app.l2nx.highfive.entity.item.auction.ItemAuctionBid;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.item.view.ItemView;
import java.time.Duration;
import java.time.Instant;
import lombok.Builder;

/**
 * What an auctioneer sells now and next.
 *
 * @param refreshed whether the window is open already
 * @param price the highest bid, or the first one there can be
 * @param next {@code null} when nothing follows yet
 */
@Builder(toBuilder = true)
public record ItemAuctionShown(
        int auctioneerId, boolean refreshed, long price, Duration timeLeft, ItemView item, Next next)
        implements ViewEvent {
    /** @param price the first bid there can be */
    public record Next(long price, Instant start, ItemView item) {}

    public static ItemAuctionShown of(ItemAuctionInstance auctions, boolean refreshed) {
        final ItemAuction current = auctions.getCurrentAuction();
        final ItemAuction next = auctions.getNextAuction();
        final ItemAuctionBid highest = current.getHighestBid();
        return ItemAuctionShown.builder()
                .auctioneerId(current.getInstanceId())
                .refreshed(refreshed)
                .price(highest == null ? current.getAuctionInitBid() : highest.getLastBid())
                .timeLeft(
                        current.getAuctionState() == ItemAuctionState.STARTED
                                ? Duration.ofMillis(current.getFinishingTimeRemaining())
                                : Duration.ZERO)
                .item(current.getItem())
                .next(
                        next == null
                                ? null
                                : new Next(
                                        next.getAuctionInitBid(),
                                        Instant.ofEpochMilli(next.getStartingTime()),
                                        next.getItem()))
                .build();
    }
}
