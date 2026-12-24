/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuctionLawsTest {
    private static final int AUCTIONEER = 32_320;
    private static final int PRIZE = 9_901;

    private final AuctionLaws laws = new AuctionLaws(Set.of("ann", "ben"), Map.of(AUCTIONEER, PRIZE));
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.BIDDERS_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "ann"),
                row("game.characters", Kind.INSERT, "id", "2", "name", "ben"),
                adena("1", 1_000),
                adena("2", 1_000),
                auction("STARTED", null));
    }

    @Test
    void accept_shouldTakeAnAuctionFromTheFirstBidToTheLastOneGivenBack() {
        commit(adena("1", 900), bid("1", 100L));
        commit(adena("2", 800), bid("2", 200L));
        commit(auction("FINISHED", "2"), prize("prize", "2"));
        commit(
                adena("1", 1_000),
                row("game.item_auction_bids", Kind.DELETE, "item_auction_id", "7", "character_id", "1"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.ended()).isOne();
    }

    @Test
    void accept_shouldTakeABidThatIsCancelledAndPlacedAgain() {
        commit(adena("1", 900), bid("1", 100L));
        commit(adena("1", 1_000), bid("1", null));
        commit(adena("1", 700), bid("1", 300L));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseABidWithoutItsAdena() {
        commit(bid("1", 100L));

        assertThat(laws.violation())
                .hasValueSatisfying(broken -> assertThat(broken).contains("2100 adena"));
    }

    @Test
    void accept_shouldRefuseAnEndWithoutTheItem() {
        commit(adena("2", 800), bid("2", 200L));
        commit(auction("FINISHED", "2"));

        assertThat(laws.violation())
                .hasValueSatisfying(broken -> assertThat(broken).contains("the item 9901"));
    }

    @Test
    void accept_shouldRefuseASecondItem() {
        commit(adena("2", 800), bid("2", 200L));
        commit(auction("FINISHED", "2"), prize("prize", "2"));
        commit(prize("another", "2"));

        assertThat(laws.violation())
                .hasValueSatisfying(broken -> assertThat(broken).contains("the item 9901"));
    }

    @Test
    void accept_shouldRefuseAWinnerWhoHasTheBidBack() {
        commit(adena("2", 800), bid("2", 200L));
        commit(auction("FINISHED", "2"), prize("prize", "2"));
        commit(adena("2", 1_000));

        assertThat(laws.violation()).isPresent();
    }

    private void commit(RowChange... changes) {
        commit(List.of(), changes);
    }

    private void commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .changes(List.of(changes))
                .marks(marks)
                .build());
    }

    private static RowChange adena(String owner, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                "adena" + owner,
                "owner_id",
                owner,
                "item_template_id",
                String.valueOf(SeededItems.ADENA),
                "count",
                String.valueOf(count));
    }

    private static RowChange prize(String id, String owner) {
        return row(
                "game.items",
                Kind.INSERT,
                "id",
                id,
                "owner_id",
                owner,
                "item_template_id",
                String.valueOf(PRIZE),
                "count",
                "1");
    }

    private static RowChange bid(String bidder, Long amount) {
        return row(
                "game.item_auction_bids",
                Kind.UPDATE,
                "item_auction_id",
                "7",
                "character_id",
                bidder,
                "bid_amount",
                amount == null ? null : amount.toString());
    }

    private static RowChange auction(String state, String winner) {
        return row(
                "game.item_auctions",
                Kind.UPDATE,
                "id",
                "7",
                "npc_id",
                String.valueOf(AUCTIONEER),
                "state",
                state,
                "winner_character_id",
                winner);
    }

    private static RowChange row(String table, Kind kind, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
