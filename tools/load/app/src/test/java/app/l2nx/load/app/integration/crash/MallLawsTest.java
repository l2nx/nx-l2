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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MallLawsTest {
    private final MallLaws laws = new MallLaws();
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.CUSTOMER_STORED),
                row("game.characters", "id", "1", "name", MallClient.NAME, "account_id", "a"),
                points(100),
                premium("2100-01-01 00:00:00+00"),
                item(SeededItems.ADENA, 10_000_000),
                item(MallLaws.COIN, 50));
    }

    @Test
    void accept_shouldTakePurchases_paidForInTheirCommit() {
        commit(points(94), item(MallLaws.PIECE, 2), purchase("p1", 2));
        commit(points(85), item(MallLaws.PIECE, 5), purchase("p2", 1), purchase("p3", 2));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.purchases()).isEqualTo(3);
    }

    @Test
    void accept_shouldTakeAPurchase_paidForWithCoins() {
        commit(item(MallLaws.COIN, 44), item(MallLaws.PIECE, 2), purchase("p1", 2));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseAPurchase_paidForWithCoinsAndPoints() {
        commit(points(94), item(MallLaws.COIN, 44), item(MallLaws.PIECE, 2), purchase("p1", 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldTakePremium_paidForInItsCommit() {
        commit(item(SeededItems.ADENA, 7_000_000), premium("2100-01-04 00:00:00+00"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.days()).isEqualTo(3);
    }

    @Test
    void accept_shouldRefuseAPurchaseWithoutItsPrice() {
        commit(item(MallLaws.PIECE, 2), purchase("p1", 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefusePointsPaidTwice() {
        commit(points(94), item(MallLaws.PIECE, 2), purchase("p1", 2));
        commit(points(88));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPurchaseThatGivesNothing() {
        commit(points(94), purchase("p1", 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefusePiecesNoPurchaseIsRecordedFor() {
        commit(points(94), item(MallLaws.PIECE, 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefusePremiumNobodyPaidFor() {
        commit(premium("2100-01-04 00:00:00+00"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAdenaThatBuysNoPremium() {
        commit(item(SeededItems.ADENA, 7_000_000));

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
                .marks(marks)
                .changes(List.of(changes))
                .build());
    }

    private static RowChange points(long points) {
        return row(
                "game.account_variables", "account_id", "a", "name", MallLaws.POINTS, "content", Long.toString(points));
    }

    private static RowChange premium(String endsAt) {
        return row("game.account_premiums", "account_id", "a", "ends_at", endsAt);
    }

    private static RowChange item(int template, long count) {
        return row(
                "game.items",
                "id",
                "item-" + template,
                "owner_id",
                "1",
                "item_template_id",
                String.valueOf(template),
                "count",
                Long.toString(count));
    }

    private static RowChange purchase(String id, int quantity) {
        return row("game.prime_shop_transactions", "id", id, "character_id", "1", "quantity", String.valueOf(quantity));
    }

    private static RowChange row(String table, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder()
                .table(table)
                .kind(Kind.UPDATE)
                .columns(columns)
                .build();
    }
}
