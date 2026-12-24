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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReputationLawsTest {
    private final ReputationLaws laws = new ReputationLaws(List.of("one", "other"));
    private int commits;

    @BeforeEach
    void begin() {
        commit(List.of(), clan("one", 100), clan("other", 100));
        commit(List.of(StreamMark.MORTALS_STORED));
    }

    @Test
    void accept_shouldTakePointsThatMove() {
        commit(List.of(), clan("one", 99), clan("other", 101));
        commit(List.of(), clan("one", 97), clan("other", 103));
        commit(List.of(), clan("one", 97));
        commit(List.of(), clan("third", 5));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.moves()).isEqualTo(2);
    }

    @Test
    void accept_shouldFindPointsOnlyOneClanHasGot() {
        commit(List.of(), clan("other", 101));
        commit(List.of(), clan("one", 99));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ");
    }

    private void commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(new Commit(commits, commits, Instant.EPOCH, List.of(changes), marks));
    }

    private static RowChange clan(String name, int points) {
        return new RowChange(
                "game.clans", Kind.UPDATE, Map.of("name", name, "reputation_score", Integer.toString(points)));
    }
}
