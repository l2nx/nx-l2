/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static app.l2nx.load.app.integration.crash.LearningLawsTest.row;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class EnchantLawsTest {
    private final EnchantLaws laws = new EnchantLaws("enchanting");
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.ENCHANTER_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "enchanting"),
                necklace(Kind.INSERT, "7", 3),
                necklace(Kind.INSERT, "8", 5),
                scrolls(10),
                blessed(10));
    }

    @Test
    void crystalsOf_shouldBeWhatTheTableGives() {
        assertThat(EnchantLaws.crystalsOf(3)).isEqualTo(64 + 18 - 32);
        assertThat(EnchantLaws.crystalsOf(4)).isEqualTo(64 + 36 - 32);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("whole")
    void accept_shouldTakeWhatEnchantsLeadTo(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).isEmpty();
    }

    static Stream<Named<RowChange[]>> whole() {
        return Stream.of(
                of("a success", scrolls(9), necklace(Kind.UPDATE, "7", 4)),
                of("a success with a blessed scroll", blessed(9), necklace(Kind.UPDATE, "7", 4)),
                of("a reset", blessed(9), necklace(Kind.UPDATE, "8", 0)),
                of("a broken one", scrolls(9), necklace(Kind.DELETE, "7", 3), crystals(50)),
                of(
                        "two successes and a failure in one commit",
                        scrolls(7),
                        necklace(Kind.DELETE, "7", 3),
                        crystals(EnchantLaws.crystalsOf(5))),
                of(
                        "a reset and a success of one, a broken other",
                        scrolls(8),
                        blessed(9),
                        necklace(Kind.UPDATE, "8", 1),
                        necklace(Kind.DELETE, "7", 3),
                        crystals(50)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halves")
    void accept_shouldNameTheHalf(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).isPresent();
    }

    static Stream<Named<RowChange[]>> halves() {
        return Stream.of(
                of("a level without its scroll", necklace(Kind.UPDATE, "7", 4)),
                of("a scroll that did nothing", scrolls(9)),
                of("a scroll that is back", scrolls(11)),
                of("two levels for a scroll", scrolls(9), necklace(Kind.UPDATE, "7", 5)),
                of("a reset by a scroll that breaks", scrolls(9), necklace(Kind.UPDATE, "8", 0)),
                of("a broken one without crystals", scrolls(9), necklace(Kind.DELETE, "7", 3)),
                of("crystals for one that is there", scrolls(9), crystals(50)),
                of("crystals given twice", scrolls(9), necklace(Kind.DELETE, "7", 3), crystals(100)),
                of("one crystal too many", scrolls(9), necklace(Kind.DELETE, "7", 3), crystals(51)),
                of("a necklace more", scrolls(9), necklace(Kind.UPDATE, "7", 4), necklace(Kind.INSERT, "9", 4)));
    }

    private static Named<RowChange[]> of(String name, RowChange... changes) {
        return Named.of(name, changes);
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

    private static RowChange necklace(Kind kind, String id, int level) {
        return item(kind, id, EnchantLaws.NECKLACE, 1, level);
    }

    private static RowChange scrolls(long count) {
        return item(Kind.UPDATE, "20", EnchantLaws.SCROLL, count, 0);
    }

    private static RowChange blessed(long count) {
        return item(Kind.UPDATE, "21", EnchantLaws.BLESSED_SCROLL, count, 0);
    }

    private static RowChange crystals(long count) {
        return item(Kind.INSERT, "22", EnchantLaws.CRYSTAL, count, 0);
    }

    private static RowChange item(Kind kind, String id, int templateId, long count, int level) {
        return row(
                "game.items",
                kind,
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                Integer.toString(templateId),
                "count",
                Long.toString(count),
                "enchant_level",
                Integer.toString(level));
    }
}
