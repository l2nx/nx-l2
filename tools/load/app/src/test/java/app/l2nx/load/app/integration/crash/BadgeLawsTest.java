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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class BadgeLawsTest {
    private final BadgeLaws laws = new BadgeLaws();
    private int commits;

    @BeforeEach
    void begin() {
        commit(row("game.characters", Kind.UPDATE, "id", "1", "name", BadgeClient.NAME), points(Kind.INSERT));
    }

    @Test
    void accept_shouldCountWhatIsGivenWithThePoints() {
        commit(points(Kind.DELETE), badges(BadgeClient.BADGES), adena(BadgeClient.ADENA));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.payments()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halves")
    void accept_shouldNameTheHalf(RowChange[] changes) {
        commit(changes);

        assertThat(laws.violation()).isPresent();
        assertThat(laws.payments()).isZero();
    }

    static Stream<Named<RowChange[]>> halves() {
        return Stream.of(
                of("points gone for nothing", points(Kind.DELETE)),
                of("badges, and the points are there", badges(BadgeClient.BADGES), adena(BadgeClient.ADENA)),
                of("badges without the adena", points(Kind.DELETE), badges(BadgeClient.BADGES)),
                of("twice as much", points(Kind.DELETE), badges(2 * BadgeClient.BADGES), adena(2 * BadgeClient.ADENA)));
    }

    @Test
    void accept_shouldKeepTheAdenaOfTheCharacterFromTheOtherLaws() {
        final RowChange ofAnother =
                row("game.items", Kind.UPDATE, "id", "9", "owner_id", "2", "item_template_id", "57", "count", "3");

        assertThat(commit(points(Kind.DELETE), badges(BadgeClient.BADGES), adena(BadgeClient.ADENA), ofAnother)
                        .changes())
                .doesNotContain(adena(BadgeClient.ADENA))
                .contains(ofAnother);
    }

    private static Named<RowChange[]> of(String name, RowChange... changes) {
        return Named.of(name, changes);
    }

    private Commit commit(RowChange... changes) {
        commits++;
        return laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(List.of())
                .changes(List.of(changes))
                .build());
    }

    private static RowChange points(Kind kind) {
        return row("game.character_territory_points", kind, "character_id", "1");
    }

    private static RowChange badges(long count) {
        return stack("20", BadgeClient.BADGE, count);
    }

    private static RowChange adena(long count) {
        return stack("21", SeededItems.ADENA, count);
    }

    private static RowChange stack(String id, int template, long count) {
        return row(
                "game.items",
                Kind.INSERT,
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                String.valueOf(template),
                "count",
                String.valueOf(count));
    }
}
