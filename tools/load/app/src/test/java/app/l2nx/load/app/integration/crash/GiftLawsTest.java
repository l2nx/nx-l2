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

class GiftLawsTest {
    private final GiftLaws laws = new GiftLaws();
    private int commits;

    @BeforeEach
    void piecesThatWait() {
        commit(
                List.of(StreamMark.GIFTS_STORED),
                row("game.characters", Kind.INSERT, Map.of("id", "1", "name", GiftClient.NAME)),
                waiting(1, 10),
                waiting(2, 1));
    }

    @Test
    void accept_shouldTakeAPartOfALine_andAWholeOne() {
        commit(waiting(1, 7), bag(3));
        commit(noLine(2), bag(4));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deliveries()).isEqualTo(2);
        assertThat(laws.emptied()).isOne();
    }

    @Test
    void accept_shouldRefusePieces_thatStillWait() {
        commit(bag(3));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefusePieces_thatNobodyHas() {
        commit(noLine(2));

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

    private static RowChange bag(long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "bag",
                        "owner_id",
                        "1",
                        "item_template_id",
                        String.valueOf(GiftLaws.ITEM),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange waiting(int line, long count) {
        return row(
                "game.character_premium_items",
                Kind.UPDATE,
                Map.of("character_id", "1", "item_num", String.valueOf(line), "item_count", String.valueOf(count)));
    }

    private static RowChange noLine(int line) {
        return row(
                "game.character_premium_items",
                Kind.DELETE,
                Map.of("character_id", "1", "item_num", String.valueOf(line)));
    }

    private static RowChange row(String table, Kind kind, Map<String, String> columns) {
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
