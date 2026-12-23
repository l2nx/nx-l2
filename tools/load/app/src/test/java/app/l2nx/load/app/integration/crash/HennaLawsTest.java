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

/** One henna is drawn, 100 dyes and a million adena are there. */
class HennaLawsTest {
    private final HennaLaws laws = new HennaLaws("drawing");
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.ENCHANTER_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "drawing"),
                henna(Kind.INSERT, 1),
                dyes(100),
                adena(1_000_000));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("whole")
    void accept_shouldTakeWhatWasDrawnAndErased(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).isEmpty();
    }

    static Stream<Named<RowChange[]>> whole() {
        return Stream.of(
                of("one drawn", henna(Kind.INSERT, 2), dyes(90), adena(963_000)),
                of("one erased", henna(Kind.DELETE, 1), dyes(105), adena(992_600)),
                of("one erased and drawn again in one commit", dyes(95), adena(955_600)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halves")
    void accept_shouldNameTheHalf(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).isPresent();
    }

    static Stream<Named<RowChange[]>> halves() {
        return Stream.of(
                of("a henna without its price", henna(Kind.INSERT, 2)),
                of("a henna without its dyes", henna(Kind.INSERT, 2), adena(963_000)),
                of("a henna without its fee", henna(Kind.INSERT, 2), dyes(90)),
                of("a price without its henna", dyes(90), adena(963_000)),
                of("dyes back for one that is there", dyes(105), adena(992_600)),
                of("an erased one without its fee", henna(Kind.DELETE, 1), dyes(105)),
                of("an erased one that gave all dyes back", henna(Kind.DELETE, 1), dyes(110), adena(992_600)));
    }

    @Test
    void accept_shouldKeepTheStacksOfTheCharacterFromTheOtherLaws() {
        final RowChange ofAnother =
                row("game.items", Kind.UPDATE, "id", "9", "owner_id", "2", "item_template_id", "57", "count", "3");

        assertThat(commit(List.of(), dyes(90), ofAnother).changes()).containsExactly(ofAnother);
    }

    private static Named<RowChange[]> of(String name, RowChange... changes) {
        return Named.of(name, changes);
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

    private static RowChange henna(Kind kind, int slot) {
        return row(
                "game.character_hennas", kind, "character_id", "1", "class_index", "0", "slot", Integer.toString(slot));
    }

    private static RowChange dyes(long count) {
        return stack("20", HennaLaws.DYE, count);
    }

    private static RowChange adena(long count) {
        return stack("21", SeededItems.ADENA, count);
    }

    private static RowChange stack(String id, int templateId, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                Integer.toString(templateId),
                "count",
                Long.toString(count));
    }
}
