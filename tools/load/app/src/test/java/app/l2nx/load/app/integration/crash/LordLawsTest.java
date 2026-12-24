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

class LordLawsTest {
    private static final int CASTLE = 2;
    private static final int OUTER_LEFT = 20_220_001;
    private static final int OUTER_RIGHT = 20_220_002;
    private static final int HP = 2;

    private final LordLaws laws = new LordLaws("ann", CASTLE);
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.LORD_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "ann"),
                row("game.clans", Kind.INSERT, "id", "a", "leader_character_id", "1"),
                treasury(0),
                adena("1", 10_000_000),
                adena("a", 1_000_000));
    }

    @Test
    void accept_shouldTakeAdenaThatGoesIntoTheTreasuryAndBack() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(adena("1", 9_500_000), treasury(500_000));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeGatesAndFunctionsForTheirPrice() {
        commit(adena("1", 7_000_000), door(OUTER_LEFT, 2), door(OUTER_RIGHT, 2));
        commit(adena("1", 6_988_000), function(Kind.INSERT, HP, 300));
        commit(adena("1", 1_968_000), door(OUTER_LEFT, 5), door(OUTER_RIGHT, 5), function(Kind.UPDATE, HP, 400));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.purchases()).isEqualTo(4);
    }

    @Test
    void accept_shouldRefuseADepositThatIsNotInTheTreasury() {
        commit(adena("1", 9_000_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAdenaThatIsStillInTheTreasury() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(adena("1", 10_000_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAGateNobodyPaidFor() {
        commit(door(OUTER_LEFT, 2), door(OUTER_RIGHT, 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseHalfAGate() {
        commit(adena("1", 7_000_000), door(OUTER_LEFT, 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseASecondFeeFromTheWarehouse() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300));
        commit(adena("a", 988_000), function(Kind.UPDATE, HP, 300));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPaidFunctionThatGoes() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300));
        commit(function(Kind.DELETE, HP, 300));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPaidFunctionWithoutTheEndOfItsPeriod() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300, null));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldLeaveTheItemsOfOthersToOtherLaws() {
        final Commit others = commit(adena("1", 9_000_000), treasury(1_000_000), adena("x", 5));

        assertThat(others.changes()).containsExactly(treasury(1_000_000), adena("x", 5));
    }

    private Commit commit(RowChange... changes) {
        return commit(List.of(), changes);
    }

    private Commit commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        return laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(marks)
                .changes(List.of(changes))
                .build());
    }

    private static RowChange adena(String owner, long count) {
        return row("game.items", Kind.UPDATE, "id", "adena-" + owner, "owner_id", owner, "count", Long.toString(count));
    }

    private static RowChange treasury(long adena) {
        return row(
                "game.castle_states",
                Kind.UPDATE,
                "castle_id",
                String.valueOf(CASTLE),
                "treasury",
                Long.toString(adena));
    }

    private static RowChange door(int door, int level) {
        return row(
                "game.castle_door_upgrades",
                Kind.UPDATE,
                "door_id",
                String.valueOf(door),
                "hp_ratio",
                String.valueOf(level));
    }

    private static RowChange function(Kind kind, int function, int level) {
        return function(kind, function, level, "2026-12-31 04:00:00+00");
    }

    private static RowChange function(Kind kind, int function, int level, String endsAt) {
        return row(
                "game.castle_functions",
                kind,
                "castle_id",
                String.valueOf(CASTLE),
                "function_type",
                String.valueOf(function),
                "function_level",
                String.valueOf(level),
                "ends_at",
                endsAt);
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> row = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            row.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(row).build();
    }
}
