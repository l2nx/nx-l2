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

class LeaseLawsTest {
    private static final int FORT = 115;
    private static final String FIRST = "2026-12-24 04:00:00+00";
    /** A period later, by another clock. */
    private static final String SECOND = "2026-12-24 04:00:04.999+00";
    /** After a server that was down. */
    private static final String LATE = "2026-12-24 04:01:00.5+00";

    private final LeaseLaws laws = new LeaseLaws(Map.of(FORT, "ann"));
    private int commits;

    @BeforeEach
    void aFortressWithTwoFunctions() {
        commit(
                row("game.characters", Kind.INSERT, Map.of("id", "1", "name", "ann")),
                row("game.clans", Kind.INSERT, Map.of("id", "a", "leader_character_id", "1")),
                adena(100_000),
                function(Kind.INSERT, LeaseLaws.PAID, FIRST),
                function(Kind.INSERT, LeaseLaws.UNPAID, FIRST));
    }

    @Test
    void accept_shouldTakeAFeeForEachPeriod_andTheEndOfWhatNobodyPays() {
        commit(adena(100_000 - LeaseLaws.PAID_FEE), function(Kind.UPDATE, LeaseLaws.PAID, SECOND));
        commit(function(Kind.DELETE, LeaseLaws.UNPAID, SECOND));
        commit(adena(100_000 - 3 * LeaseLaws.PAID_FEE), function(Kind.UPDATE, LeaseLaws.PAID, LATE));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.payments()).containsExactly(Map.entry(FORT, 2));
        assertThat(laws.unpaid()).isEmpty();
    }

    @Test
    void accept_shouldRefuseAFeeWithoutItsPeriod() {
        commit(adena(100_000 - LeaseLaws.PAID_FEE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPeriodWithoutItsFee() {
        commit(function(Kind.UPDATE, LeaseLaws.PAID, SECOND));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseTwoFeesForOnePeriod() {
        commit(adena(100_000 - 2 * LeaseLaws.PAID_FEE), function(Kind.UPDATE, LeaseLaws.PAID, SECOND));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseTheEndOfWhatIsPaid() {
        commit(function(Kind.DELETE, LeaseLaws.PAID, FIRST));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseWhatNobodyPays_whenItIsBack() {
        commit(function(Kind.DELETE, LeaseLaws.UNPAID, FIRST));
        commit(function(Kind.INSERT, LeaseLaws.UNPAID, SECOND));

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

    private static RowChange adena(long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "adena",
                        "owner_id",
                        "a",
                        "item_template_id",
                        String.valueOf(SeededItems.ADENA),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange function(Kind kind, int type, String end) {
        return row(
                "game.fort_functions",
                kind,
                Map.of("fort_id", String.valueOf(FORT), "function_type", String.valueOf(type), "ends_at", end));
    }

    private static RowChange row(String table, Kind kind, Map<String, String> columns) {
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
