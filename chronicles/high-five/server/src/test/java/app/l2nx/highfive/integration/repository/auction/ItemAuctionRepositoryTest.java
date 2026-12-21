/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.auction;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.auction.ItemAuctionRepository;
import app.l2nx.highfive.repository.auction.model.BidOfAuction;
import app.l2nx.highfive.repository.auction.model.ItemAuctionBidRow;
import app.l2nx.highfive.repository.auction.model.ItemAuctionRow;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ItemAuctionRepositoryTest extends RepositoryTest {
    private static final AtomicInteger NPC_IDS = new AtomicInteger(32_000);

    private final ItemAuctionRepository repository = new ItemAuctionRepository(JDBC, registry);

    @Nested
    class Create {
        @Test
        void create_shouldAssignIdAndStoreAuction() {
            final int npc = NPC_IDS.incrementAndGet();
            final ItemAuctionRow auction = auction(npc);

            final int id = repository.create(auction);

            assertThat(repository.findByInstance(npc))
                    .containsExactly(auction.toBuilder().auctionId(id).build());
        }

        @Test
        void create_shouldReturnTheSameId_whenTheSameAuctionIsCreatedAgain() {
            final int npc = NPC_IDS.incrementAndGet();
            final int first = repository.create(auction(npc));

            final int again = repository.create(auction(npc));

            assertThat(again).isEqualTo(first);
            assertThat(repository.findByInstance(npc)).hasSize(1);
        }

        @Test
        void create_shouldNeverReuseId_whenPreviousDeleted() {
            final int first = repository.create(auction(NPC_IDS.incrementAndGet()));
            repository.delete(first);

            assertThat(repository.create(auction(NPC_IDS.incrementAndGet()))).isGreaterThan(first);
        }
    }

    @Nested
    class FindByInstance {
        @Test
        void findByInstance_shouldReturnTheAuctionsOfTheNpcInIdOrder() {
            final int npc = NPC_IDS.incrementAndGet();
            final int first = repository.create(auction(npc));
            final int second = repository.create(auction(npc).toBuilder()
                    .startingTime(NOW.plusSeconds(7200))
                    .endingTime(NOW.plusSeconds(10_800))
                    .build());
            repository.create(auction(NPC_IDS.incrementAndGet()));

            assertThat(repository.findByInstance(npc))
                    .extracting(ItemAuctionRow::auctionId)
                    .containsExactly(first, second);
        }

        @Test
        void findBidsByInstance_shouldReturnTheBidsOfTheNpcsAuctions() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            final ItemAuctionBidRow bid = bid(1000);
            repository.saveBid(id, bid);
            repository.saveBid(repository.create(auction(NPC_IDS.incrementAndGet())), bid(1500));

            assertThat(repository.findBidsByInstance(npc)).containsExactly(new BidOfAuction(id, bid));
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldStoreTheAuctionAsGiven() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            final ItemAuctionRow started = auction(npc).toBuilder()
                    .auctionId(id)
                    .endingTime(NOW.plusSeconds(7200))
                    .state(ItemAuctionState.STARTED)
                    .build();

            repository.save(started);

            assertThat(repository.findByInstance(npc)).containsExactly(started);
        }

        @Test
        void save_shouldInsertTheAuctionUnderItsId_whenTheDatabaseHasNone() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            repository.delete(id);
            final ItemAuctionRow stored = auction(npc).toBuilder().auctionId(id).build();

            repository.save(stored);

            assertThat(repository.findByInstance(npc)).containsExactly(stored);
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldRemoveAuctionWithBids() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            repository.saveBid(id, bid(1000));

            repository.delete(id);

            assertThat(repository.findByInstance(npc)).isEmpty();
            assertThat(repository.findBidsByInstance(npc)).isEmpty();
        }
    }

    @Nested
    class SaveBid {
        @Test
        void saveBid_shouldInsertThenRaiseBid() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            final ItemAuctionBidRow bid = bid(1000);
            repository.saveBid(id, bid);
            final ItemAuctionBidRow raised = bid.toBuilder().lastBid(2000).build();

            repository.saveBid(id, raised);

            assertThat(repository.findBidsByInstance(npc)).containsExactly(new BidOfAuction(id, raised));
        }

        @Test
        void saveBid_shouldStoreCancelledBidAsNull() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            final ItemAuctionBidRow cancelled = bid(-1);

            repository.saveBid(id, cancelled);

            assertThat(JDBC.sql("SELECT bid_amount IS NULL FROM item_auction_bids WHERE item_auction_id = ?")
                            .param(id)
                            .query(Boolean.class)
                            .single())
                    .isTrue();
            assertThat(repository.findBidsByInstance(npc)).containsExactly(new BidOfAuction(id, cancelled));
        }
    }

    @Nested
    class DeleteBid {
        @Test
        void deleteBid_shouldRemoveOnlyThePlayersBid() {
            final int npc = NPC_IDS.incrementAndGet();
            final int id = repository.create(auction(npc));
            final ItemAuctionBidRow removed = bid(1000);
            final ItemAuctionBidRow kept = bid(1500);
            repository.saveBid(id, removed);
            repository.saveBid(id, kept);

            repository.deleteBid(id, removed.characterId());

            assertThat(repository.findBidsByInstance(npc)).containsExactly(new BidOfAuction(id, kept));
        }
    }

    private static ItemAuctionRow auction(int npc) {
        return ItemAuctionRow.builder()
                .instanceId(npc)
                .auctionItemId(7)
                .startingTime(NOW)
                .endingTime(NOW.plusSeconds(3600))
                .state(ItemAuctionState.CREATED)
                .build();
    }

    private ItemAuctionBidRow bid(long amount) {
        return ItemAuctionBidRow.builder()
                .characterId(registry.handleOf(insertCharacter()))
                .lastBid(amount)
                .build();
    }
}
