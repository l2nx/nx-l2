/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.auction;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.repository.References;
import app.l2nx.highfive.repository.auction.model.BidOfAuction;
import app.l2nx.highfive.repository.auction.model.ItemAuctionBidRow;
import app.l2nx.highfive.repository.auction.model.ItemAuctionRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ItemAuctionRepository {
    private static final long CANCELLED_BID = -1;

    private static final String SELECT_BY_NPC = """
        SELECT id, npc_id, auction_item_id, starts_at, ends_at, state, winner_character_id
        FROM item_auctions
        WHERE npc_id = ?
        ORDER BY id\
        """;
    // The insert's own row is not visible to the second select in the same statement, so a new row comes from the
    // first.
    private static final String INSERT_AUCTION = """
        WITH inserted AS (
            INSERT INTO item_auctions (npc_id, auction_item_id, starts_at, ends_at, state)
            VALUES (:npc, :item, :startsAt, :endsAt, :state)
            ON CONFLICT (npc_id, starts_at) DO NOTHING
            RETURNING id
        )
        SELECT id FROM inserted
        UNION ALL
        SELECT id FROM item_auctions WHERE npc_id = :npc AND starts_at = :startsAt\
        """;
    // The id was assigned by create; a row the database lost is written back under it. The winner of a stored row is
    // written by the finish alone. It may commit while a save still holds the state before it: finished stays finished.
    private static final String UPSERT_AUCTION = """
        INSERT INTO item_auctions (id, npc_id, auction_item_id, starts_at, ends_at, state, winner_character_id)
        OVERRIDING SYSTEM VALUE
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (id) DO UPDATE SET
            npc_id = EXCLUDED.npc_id,
            auction_item_id = EXCLUDED.auction_item_id,
            starts_at = EXCLUDED.starts_at,
            ends_at = EXCLUDED.ends_at,
            state = CASE WHEN item_auctions.state = 'FINISHED' THEN item_auctions.state ELSE EXCLUDED.state END\
        """;
    private static final String FINISH =
            "UPDATE item_auctions SET state = 'FINISHED', winner_character_id = ? WHERE id = ? AND state = 'STARTED'";
    private static final String DELETE_AUCTION = "DELETE FROM item_auctions WHERE id = ?";
    private static final String SELECT_BIDS_BY_NPC = """
        SELECT b.item_auction_id, b.character_id, b.bid_amount
        FROM item_auction_bids b
        JOIN item_auctions a ON a.id = b.item_auction_id
        WHERE a.npc_id = ?\
        """;
    private static final String UPSERT_BID = """
        INSERT INTO item_auction_bids (item_auction_id, character_id, bid_amount)
        VALUES (?, ?, ?)
        ON CONFLICT (item_auction_id, character_id) DO UPDATE SET bid_amount = EXCLUDED.bid_amount\
        """;
    private static final String DELETE_BID =
            "DELETE FROM item_auction_bids WHERE item_auction_id = ? AND character_id = ?";

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    /** @return the auctions of the auctioneer in id order, the order they were created in */
    public List<ItemAuctionRow> findByInstance(int instanceId) {
        return jdbcClient
                .sql(SELECT_BY_NPC)
                .param(instanceId)
                .query((rs, rowNum) -> ItemAuctionRow.builder()
                        .auctionId(rs.getInt("id"))
                        .instanceId(rs.getInt("npc_id"))
                        .auctionItemId(rs.getInt("auction_item_id"))
                        .startingTime(JdbcTimes.instant(rs, "starts_at"))
                        .endingTime(JdbcTimes.instant(rs, "ends_at"))
                        .state(ItemAuctionState.valueOf(rs.getString("state")))
                        .winnerId(handleOrNull(rs.getObject("winner_character_id", UUID.class)))
                        .build())
                .list();
    }

    /**
     * The {@code auctionId} of the argument is not read; the database assigns the returned id. An auctioneer starts one
     * auction at a time, so the same auction created again returns the stored row's id.
     */
    public int create(ItemAuctionRow auction) {
        return jdbcClient
                .sql(INSERT_AUCTION)
                .param("npc", auction.instanceId())
                .param("item", auction.auctionItemId())
                .param("startsAt", JdbcTimes.utc(auction.startingTime()))
                .param("endsAt", JdbcTimes.utc(auction.endingTime()))
                .param("state", auction.state().name())
                .query(Integer.class)
                .list()
                .getFirst();
    }

    public void save(ItemAuctionRow auction) {
        jdbcClient
                .sql(UPSERT_AUCTION)
                .param(auction.auctionId())
                .param(auction.instanceId())
                .param(auction.auctionItemId())
                .param(JdbcTimes.utc(auction.startingTime()))
                .param(JdbcTimes.utc(auction.endingTime()))
                .param(auction.state().name())
                .param(auction.winnerId() == null ? null : References.required(registry, auction.winnerId()))
                .update();
    }

    public boolean finish(int auctionId, UUID winnerId) {
        return jdbcClient.sql(FINISH).param(winnerId).param(auctionId).update() == 1;
    }

    /** Deletes the auction with its bids. */
    public void delete(int auctionId) {
        jdbcClient.sql(DELETE_AUCTION).param(auctionId).update();
    }

    public List<BidOfAuction> findBidsByInstance(int instanceId) {
        return jdbcClient
                .sql(SELECT_BIDS_BY_NPC)
                .param(instanceId)
                .query((rs, rowNum) -> BidOfAuction.builder()
                        .auctionId(rs.getInt("item_auction_id"))
                        .bid(bid(rs))
                        .build())
                .list();
    }

    public void saveBid(int auctionId, ItemAuctionBidRow bid) {
        jdbcClient
                .sql(UPSERT_BID)
                .param(auctionId)
                .param(References.required(registry, bid.characterId()))
                .param(bid.lastBid() == CANCELLED_BID ? null : bid.lastBid())
                .update();
    }

    public void deleteBid(int auctionId, int characterId) {
        registry.findId(characterId)
                .ifPresent(id ->
                        jdbcClient.sql(DELETE_BID).param(auctionId).param(id).update());
    }

    private Integer handleOrNull(UUID id) {
        return id == null ? null : registry.handleOf(id);
    }

    private ItemAuctionBidRow bid(ResultSet rs) throws SQLException {
        final Long bid = rs.getObject("bid_amount", Long.class);
        return ItemAuctionBidRow.builder()
                .characterId(registry.handleOf(rs.getObject("character_id", UUID.class)))
                .lastBid(bid == null ? CANCELLED_BID : bid)
                .build();
    }
}
