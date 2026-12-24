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

class HallLawsTest {
    private static final int HALL = 22;
    private static final long LEASE = 500;

    private final HallLaws laws = new HallLaws(Set.of("ann", "ben"), HALL, LEASE);
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.HALL_BIDDERS_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "ann"),
                row("game.characters", Kind.INSERT, "id", "2", "name", "ben"),
                row("game.clans", Kind.INSERT, "id", "a", "leader_character_id", "1"),
                row("game.clans", Kind.INSERT, "id", "b", "leader_character_id", "2"),
                adena("a", 10_000),
                adena("b", 10_000));
    }

    @Test
    void accept_shouldTakeASaleFromTheFirstBidToTheFirstLease() {
        commit(adena("a", 9_000), bid("a", 1_000));
        commit(adena("b", 8_000), bid("b", 2_000));
        commit(adena("a", 7_000), bid("a", 3_000));
        commit(owned("a", false), gone("a"), gone("b"), adena("b", 9_800));
        commit(owned("a", true), adena("a", 6_500));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.isSold()).isTrue();
    }

    @Test
    void accept_shouldTakeABidBackButForATenth() {
        commit(adena("a", 9_000), bid("a", 1_000));
        commit(adena("a", 9_900), gone("a"));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseABidThatIsGivenBackWhole() {
        commit(adena("a", 9_000), bid("a", 1_000));
        commit(adena("a", 10_000), gone("a"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARefundApartFromItsBid() {
        commit(adena("a", 9_000), bid("a", 1_000));
        commit(gone("a"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAHallForNoBid() {
        commit(owned("a", false));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseALeaseThatIsNotPaid() {
        commit(adena("a", 9_000), bid("a", 1_000));
        commit(owned("a", true), gone("a"));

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

    private static RowChange adena(String clan, long count) {
        return row("game.items", Kind.UPDATE, "id", "adena" + clan, "owner_id", clan, "count", String.valueOf(count));
    }

    private static RowChange bid(String clan, long amount) {
        return row(
                "game.clan_hall_auction_bids",
                Kind.UPDATE,
                "clan_hall_id",
                "22",
                "clan_id",
                clan,
                "bid_amount",
                String.valueOf(amount));
    }

    private static RowChange gone(String clan) {
        return row("game.clan_hall_auction_bids", Kind.DELETE, "clan_hall_id", "22", "clan_id", clan);
    }

    private static RowChange owned(String clan, boolean paid) {
        return row(
                "game.clan_hall_states",
                Kind.UPDATE,
                "clan_hall_id",
                "22",
                "owner_clan_id",
                clan,
                "paid",
                String.valueOf(paid));
    }

    private static RowChange row(String table, Kind kind, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
