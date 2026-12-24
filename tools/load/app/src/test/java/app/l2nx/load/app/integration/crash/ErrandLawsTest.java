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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ErrandLawsTest {
    private static final long ADENA = 1_000_000;

    private final ErrandLaws laws = new ErrandLaws();
    private int commits;

    @BeforeEach
    void aDwarfWithItsProof() {
        commit(
                List.of(StreamMark.ERRANDS_STORED),
                dwarf(10, ErrandLaws.DWARVEN_FIGHTER),
                item(SeededItems.ADENA, ADENA),
                item(ErrandLaws.PROOF, 1));
    }

    @Test
    void accept_shouldTakeEachErrand_inACommitOfItsOwn() {
        commit(dwarf(20, ErrandLaws.DWARVEN_FIGHTER), item(SeededItems.ADENA, ADENA - ErrandLaws.FARE));
        commit(
                dwarf(20, ErrandLaws.SCAVENGER),
                noItem(ErrandLaws.PROOF),
                item(ErrandLaws.COUPON, ErrandLaws.COUPONS_OF_A_TRANSFER));
        commit(item(ErrandLaws.COUPON, ErrandLaws.COUPONS_OF_A_TRANSFER - 1), item(ErrandLaws.WEAPON, 1));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.journeys()).isOne();
        assertThat(laws.transfers()).isOne();
        assertThat(laws.exchanges()).isOne();
    }

    @Test
    void accept_shouldTakeAllErrandsInOneCommit() {
        commit(
                dwarf(10, ErrandLaws.SCAVENGER),
                item(SeededItems.ADENA, ADENA - 2 * ErrandLaws.FARE),
                noItem(ErrandLaws.PROOF),
                item(ErrandLaws.COUPON, ErrandLaws.COUPONS_OF_A_TRANSFER - 1),
                item(ErrandLaws.WEAPON, 1));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeAnotherPlace_whileNoServerIsRunning() {
        commit(List.of(StreamMark.STARTING));
        commit(dwarf(20, ErrandLaws.DWARVEN_FIGHTER));
        commit(List.of(StreamMark.STARTED));

        assertThat(laws.violation()).isEmpty();

        commit(dwarf(30, ErrandLaws.DWARVEN_FIGHTER));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAFare_withoutTheWay() {
        commit(item(SeededItems.ADENA, ADENA - ErrandLaws.FARE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseTwoFares_forOneWay() {
        commit(dwarf(20, ErrandLaws.DWARVEN_FIGHTER), item(SeededItems.ADENA, ADENA - 2 * ErrandLaws.FARE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAWay_withoutTheFare() {
        commit(dwarf(20, ErrandLaws.DWARVEN_FIGHTER));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseATransfer_thatLeavesTheProof() {
        commit(dwarf(10, ErrandLaws.SCAVENGER), item(ErrandLaws.COUPON, ErrandLaws.COUPONS_OF_A_TRANSFER));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseCoupons_withoutTheClass() {
        commit(noItem(ErrandLaws.PROOF), item(ErrandLaws.COUPON, ErrandLaws.COUPONS_OF_A_TRANSFER));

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

    private static RowChange dwarf(int x, int classId) {
        return row(
                "game.characters",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "1",
                        "name",
                        ErrandClient.NAME,
                        "x",
                        String.valueOf(x),
                        "y",
                        "5",
                        "class_id",
                        String.valueOf(classId)));
    }

    private static RowChange item(int templateId, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "item " + templateId,
                        "owner_id",
                        "1",
                        "item_template_id",
                        String.valueOf(templateId),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange noItem(int templateId) {
        return row("game.items", Kind.DELETE, Map.of("id", "item " + templateId));
    }

    private static RowChange row(String table, Kind kind, Map<String, String> columns) {
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
