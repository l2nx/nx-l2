/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.item.auction.ItemAuction;
import app.l2nx.highfive.entity.item.auction.ItemAuctionBid;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown.Next;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ItemAuctionShownTest {
    private static final int AUCTIONEER = 32_320;
    private static final ItemView SWORD = item(1);
    private static final ItemView SHIELD = item(2);

    private final ItemAuctionInstance auctions = mock(ItemAuctionInstance.class);
    private final ItemAuction current = mock(ItemAuction.class);

    private static ItemView item(int template) {
        return ItemView.builder()
                .itemTemplateId(template)
                .count(1)
                .enchantOptions(List.of())
                .build();
    }

    @BeforeEach
    void anAuctionOfASword() {
        when(auctions.getCurrentAuction()).thenReturn(current);
        when(current.getInstanceId()).thenReturn(AUCTIONEER);
        when(current.getItem()).thenReturn(SWORD);
        when(current.getAuctionInitBid()).thenReturn(100L);
        when(current.getFinishingTimeRemaining()).thenReturn(5_500L);
    }

    @Test
    void of_shouldShowTheHighestBid_andWhatComesNext() {
        final ItemAuctionBid highest = mock(ItemAuctionBid.class);
        when(highest.getLastBid()).thenReturn(300L);
        when(current.getHighestBid()).thenReturn(highest);
        when(current.getAuctionState()).thenReturn(ItemAuctionState.STARTED);
        final ItemAuction next = mock(ItemAuction.class);
        when(next.getAuctionInitBid()).thenReturn(200L);
        when(next.getStartingTime()).thenReturn(9_000L);
        when(next.getItem()).thenReturn(SHIELD);
        when(auctions.getNextAuction()).thenReturn(next);

        assertThat(ItemAuctionShown.of(auctions, true))
                .isEqualTo(new ItemAuctionShown(
                        AUCTIONEER,
                        true,
                        300,
                        Duration.ofMillis(5_500),
                        SWORD,
                        new Next(200, Instant.ofEpochSecond(9), SHIELD)));
    }

    @Test
    void of_shouldShowTheFirstBid_andNoTime_beforeAnybodyBidsInOneThatHasNotBegun() {
        when(current.getAuctionState()).thenReturn(ItemAuctionState.CREATED);

        assertThat(ItemAuctionShown.of(auctions, false))
                .isEqualTo(new ItemAuctionShown(AUCTIONEER, false, 100, Duration.ZERO, SWORD, null));
    }
}
