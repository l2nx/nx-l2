/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The end of a sale moves the adena of every bidder: whatever happens to its save, the database holds all of it or none. */
class ClanHallAuctionMoneyJdbcTest extends ClanLoopFixture {
    private static final int HALL = 6_900;
    private static final long STOCK = 10_000;
    private static final long HIGHEST_BID = 5_000;
    private static final long NEXT_BID = 3_000;
    private static final long BEFORE = 2 * STOCK + HIGHEST_BID + NEXT_BID;
    /** The hall is paid for, and a tenth of the losing bid is withheld. */
    private static final long AFTER = BEFORE - NEXT_BID - HIGHEST_BID / 10;

    private ClanHallAuctionManager manager;
    private UUID nextId;

    enum Answer {
        COMMITTED,
        ROLLED_BACK,
        LOST_AFTER_THE_COMMIT
    }

    /** The clan of the highest bid has won a hall in a siege since. */
    @BeforeEach
    void storeSale() {
        nextId = own.add(insertClan());
        bound.add(bind(ClanHallData.class, mock(ClanHallData.class)));
        JDBC.sql("DELETE FROM clan_hall_auctions WHERE clan_hall_id = ?")
                .param(HALL)
                .update();
        JDBC.sql("INSERT INTO clan_hall_auctions (clan_hall_id, starting_bid, ends_at) VALUES (?, 100, ?)")
                .params(HALL, JdbcTimes.utc(WorldLoopExtension.WALL_START.plus(Duration.ofDays(7))))
                .update();
        storeBidder(clanId, HIGHEST_BID);
        storeBidder(nextId, NEXT_BID);

        manager = new ClanHallAuctionManager(new ClanHallAuctionRepository(jdbc, registry));
        when(ClanHallAuctionManager.getInstance()).thenReturn(manager);
        WorldLoopExtension.runInPass(() -> {
            table.load();
            manager.load();
            final ClanHallTable halls = ClanHallTable.getInstance();
            when(halls.loaded()).thenReturn(true);
            when(halls.getAbstractHallByOwner(clan())).thenReturn(mock(SiegableHall.class));
        });
    }

    private static void storeBidder(UUID clan, long bid) {
        insertItem(clan, Inventory.ADENA_ID, STOCK);
        JDBC.sql("UPDATE items SET location = 'CLANWH', location_slot = NULL WHERE owner_id = ?")
                .param(clan)
                .update();
        JDBC.sql("INSERT INTO clan_hall_auction_bids (clan_hall_id, clan_id, bid_amount, bid_at) VALUES (?, ?, ?, ?)")
                .params(HALL, clan, bid, JdbcTimes.utc(WorldLoopExtension.WALL_START.minusSeconds(60)))
                .update();
        JDBC.sql("UPDATE clans SET bid_clan_hall_id = ? WHERE id = ?")
                .params(HALL, clan)
                .update();
    }

    @ParameterizedTest
    @EnumSource
    void endAuction_shouldKeepTheAdenaOfTheBidders_whateverBecomesOfItsSave(Answer answer) {
        assertThat(adenaInTheDatabase()).isEqualTo(BEFORE);
        unanswered = answer == Answer.ROLLED_BACK ? 1 : 0;
        committedUnanswered = answer == Answer.LOST_AFTER_THE_COMMIT ? 1 : 0;
        final Set<Long> seen = new HashSet<>();

        WorldLoopExtension.runInPass(() -> manager.getAuction(HALL).endAuction());
        for (int pass = 0; pass < 60; pass++) {
            while (!executor.isEmpty()) {
                executor.poll().run();
                seen.add(adenaInTheDatabase());
            }
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }

        assertThat(unanswered + committedUnanswered)
                .as("the failure has happened")
                .isZero();
        assertThat(seen).as("a stop at any moment").isSubsetOf(BEFORE, AFTER).contains(AFTER);
        assertThat(adenaOf(clanId)).as("the highest bidder").isEqualTo(STOCK + HIGHEST_BID * 9 / 10);
        assertThat(adenaOf(nextId)).as("the winner").isEqualTo(STOCK);
        assertThat(bids()).isZero();
        assertThat(List.of(clanId, nextId))
                .as("clans that bid somewhere")
                .noneMatch(id -> is("SELECT bid_clan_hall_id IS NOT NULL FROM clans WHERE id = ?", id));
    }

    private long adenaInTheDatabase() {
        return adenaOf(clanId) + adenaOf(nextId) + bids();
    }

    private static long adenaOf(UUID owner) {
        return JDBC.sql("SELECT coalesce(sum(count), 0) FROM items WHERE owner_id = ? AND item_template_id = ?")
                .params(owner, Inventory.ADENA_ID)
                .query(Long.class)
                .single();
    }

    private static long bids() {
        return JDBC.sql("SELECT coalesce(sum(bid_amount), 0) FROM clan_hall_auction_bids WHERE clan_hall_id = ?")
                .param(HALL)
                .query(Long.class)
                .single();
    }
}
