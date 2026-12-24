/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static app.l2nx.load.app.integration.crash.LearningLawsTest.row;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

class CafeLawsTest {
    private final CafeLaws laws = new CafeLaws();

    @Test
    void accept_shouldTakeThePointsOfThePeriodsThatHavePassed() {
        commit(30, 3);

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.most()).isEqualTo(30);
    }

    @Test
    void accept_shouldNameThePointsOfAPeriodTooMany() {
        commit(40, 3);

        assertThat(laws.violation()).hasValueSatisfying(told -> assertThat(told).contains("40 points for 3 seconds"));
    }

    private void commit(int points, int seconds) {
        laws.accept(Commit.builder()
                .number(1)
                .transactionId(1)
                .marks(List.of())
                .changes(List.of(row(
                        "game.characters",
                        Kind.UPDATE,
                        "name",
                        "bot",
                        "pc_cafe_points",
                        String.valueOf(points),
                        "online_time_s",
                        String.valueOf(seconds))))
                .build());
    }
}
