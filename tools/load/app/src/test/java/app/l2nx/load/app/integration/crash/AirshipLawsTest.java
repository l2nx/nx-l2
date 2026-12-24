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

class AirshipLawsTest {
    private final AirshipLaws laws = new AirshipLaws();
    private int commits;

    @BeforeEach
    void captainAshore() {
        commit(
                List.of(StreamMark.CAPTAIN_STORED),
                captainAt(AirshipLaws.SHORE_X, AirshipLaws.SHORE_Y),
                airship(false),
                stones(100));
    }

    @Test
    void accept_shouldTakeTheStones_withTheAirshipTheyPayFor() {
        commit(stones(95), airship(true));
        commit(airship(false));
        commit(airship(true), stones(90));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.summons()).isEqualTo(2);
        assertThat(laws.putAway()).isOne();
    }

    @Test
    void accept_shouldRefuseStones_thatPayForNothing() {
        commit(stones(95));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAnAirship_thatCostNothing() {
        commit(airship(true));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseStones_forAnAirshipThatIsPaidForAlready() {
        commit(stones(95), airship(true));
        commit(stones(90), airship(true));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseACaptain_whoIsStoredOnBoard() {
        commit(captainAt(-246_445, 252_331));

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

    private static RowChange captainAt(int x, int y) {
        return row(
                "game.characters",
                Map.of(
                        "id",
                        "1",
                        "name",
                        CaptainClient.NAME,
                        "clan_id",
                        "2",
                        "x",
                        String.valueOf(x),
                        "y",
                        String.valueOf(y)));
    }

    private static RowChange airship(boolean paid) {
        return row("game.airships", Map.of("clan_id", "2", "fuel", "600", "summon_paid", String.valueOf(paid)));
    }

    private static RowChange stones(long count) {
        return row(
                "game.items",
                Map.of(
                        "id",
                        "bag",
                        "owner_id",
                        "1",
                        "item_template_id",
                        String.valueOf(AirshipLaws.STONE),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange row(String table, Map<String, String> columns) {
        return RowChange.builder()
                .table(table)
                .kind(Kind.UPDATE)
                .columns(columns)
                .build();
    }
}
