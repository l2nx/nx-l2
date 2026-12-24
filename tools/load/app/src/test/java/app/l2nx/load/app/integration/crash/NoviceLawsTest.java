/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NoviceLawsTest {
    private final NoviceLaws laws = new NoviceLaws();
    private int commits;

    @BeforeEach
    void aNovice() {
        commit(row("game.characters", Map.of("id", "1", "name", NoviceClient.NAME)), record("Started"));
    }

    @Test
    void accept_shouldTakeCoupons_thatAreOnRecord() {
        commit(coupons(NoviceLaws.COUPONS_OF_A_NOVICE), record("Completed"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.areGiven()).isTrue();
    }

    @Test
    void accept_shouldRefuseCoupons_thatAreNotOnRecord() {
        commit(coupons(NoviceLaws.COUPONS_OF_A_NOVICE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARecord_withoutTheCoupons() {
        commit(record("Completed"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseCoupons_givenTwice() {
        commit(coupons(2 * NoviceLaws.COUPONS_OF_A_NOVICE), record("Completed"));

        assertThat(laws.violation()).isPresent();
    }

    private void commit(RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(List.of())
                .changes(List.of(changes))
                .build());
    }

    private static RowChange coupons(long count) {
        return row(
                "game.items",
                Map.of(
                        "id",
                        "coupons",
                        "owner_id",
                        "1",
                        "item_template_id",
                        String.valueOf(NoviceLaws.COUPON),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange record(String state) {
        return row(
                "game.character_quests",
                Map.of(
                        "character_id", "1",
                        "quest_name", "Q00207_NewbieWeaponCoupon",
                        "name", "<state>",
                        "content", state));
    }

    private static RowChange row(String table, Map<String, String> columns) {
        return RowChange.builder()
                .table(table)
                .kind(Kind.UPDATE)
                .columns(columns)
                .build();
    }
}
