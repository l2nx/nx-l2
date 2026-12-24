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
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LootLawsTest {
    private static final int BONES = 1;
    private static final int SHIELD = 2;
    private static final int OF_OTHERS = 3;

    private final LootLaws laws = new LootLaws(Set.of(BONES, SHIELD));
    private int commits;

    @BeforeEach
    void start() {
        mark(StreamMark.STARTED);
        commit(item(Kind.INSERT, "bones", BONES, 5), item(Kind.INSERT, "shield", SHIELD, 1));
    }

    @Test
    void accept_shouldTakeWhatComesAndMoves() {
        commit(item(Kind.INSERT, "more", BONES, 3));
        commit(item(Kind.UPDATE, "bones", BONES, 8), item(Kind.DELETE, "more", BONES, 3));
        commit(item(Kind.UPDATE, "bones", BONES, 2), item(Kind.INSERT, "part", BONES, 6));
        commit(item(Kind.INSERT, "arrow", OF_OTHERS, 1));
        commit(item(Kind.DELETE, "arrow", OF_OTHERS, 1));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.totals()).isEqualTo(Map.of("1", 8L, "2", 1L));
    }

    @Test
    void accept_shouldTakeWhatAStartRemovesFromTheGround() {
        mark(StreamMark.STARTING);
        commit(item(Kind.DELETE, "shield", SHIELD, 1));
        mark(StreamMark.STARTED);

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldFindAStackThatLeavesOneBagBeforeItIsInTheOther() {
        commit(item(Kind.UPDATE, "bones", BONES, 2));
        commit(item(Kind.INSERT, "part", BONES, 3));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ");
    }

    @Test
    void accept_shouldFindAThingThatIsGone() {
        commit(item(Kind.DELETE, "shield", SHIELD, 1));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ");
    }

    private void mark(StreamMark mark) {
        commits++;
        laws.accept(new Commit(commits, commits, Instant.EPOCH, List.of(), List.of(mark)));
    }

    private void commit(RowChange... changes) {
        commits++;
        laws.accept(new Commit(commits, commits, Instant.EPOCH, List.of(changes), List.of()));
    }

    private static RowChange item(Kind kind, String id, int template, long count) {
        return new RowChange(
                "game.items",
                kind,
                kind == Kind.DELETE
                        ? Map.of("id", id)
                        : Map.of(
                                "id",
                                id,
                                "item_template_id",
                                Integer.toString(template),
                                "count",
                                Long.toString(count)));
    }
}
