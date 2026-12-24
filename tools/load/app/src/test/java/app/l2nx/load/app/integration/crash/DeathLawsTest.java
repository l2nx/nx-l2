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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DeathLawsTest {
    private static final int THING = 21;

    private final DeathLaws laws = new DeathLaws("victim", THING);
    private int commits;

    @BeforeEach
    void begin() {
        commit(List.of(StreamMark.MORTALS_STORED), victim(1_000, 0, 500), thing(Kind.INSERT, "1"));
    }

    @Test
    void accept_shouldTakeDeathsAndResurrections() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null));
        commit(thing(Kind.UPDATE, "2"));
        commit(victim(1_000, 0, 350));
        commit(thing(Kind.UPDATE, "1"));
        commit(victim(900, 1_000, 0), thing(Kind.UPDATE, null));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deaths()).isEqualTo(2);
        assertThat(laws.resurrections()).isOne();
    }

    @Test
    void accept_shouldTakeADeathThatIsTakenBackInTheSameCommit() {
        commit(victim(1_000, 0, 400), thing(Kind.UPDATE, "2"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deaths()).isOne();
    }

    @Test
    void accept_shouldTakeKarmaThatIsGiven() {
        commit(victim(1_000, 0, 900));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deaths()).isZero();
    }

    @Test
    void accept_shouldTakeWhatTheTestChangesBeforeAStart() {
        commit(List.of(StreamMark.STARTING));
        commit(thing(Kind.DELETE, "1"));
        commit(List.of(StreamMark.MORTALS_STORED), victim(1_000, 0, 0));
        commit(victim(1_000, 0, 500));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldFindAThingLostWithoutTheRestOfTheDeath() {
        commit(thing(Kind.UPDATE, null));

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 ").contains("1 things have left");
    }

    @Test
    void accept_shouldFindADeathWithoutTheLossOfAThing() {
        commit(victim(900, 1_000, 400));

        assertThat(laws.violation()).get().asString().contains("0 things have left");
    }

    @Test
    void accept_shouldFindExperienceLostInACommitOfItsOwn() {
        commit(victim(1_000, 0, 400), thing(Kind.UPDATE, null));
        commit(victim(900, 1_000, 400));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ");
    }

    @Test
    void accept_shouldFindExperienceGivenBackTwice() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null));
        commit(victim(1_000, 0, 400));
        commit(victim(1_100, 0, 400));

        assertThat(laws.violation()).get().asString().startsWith("Commit 4 ").contains("from nowhere");
    }

    @Test
    void accept_shouldFindAResurrectionThatGivesNothingBack() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null));
        commit(victim(900, 0, 400));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("has not given victim back");
    }

    @Test
    void accept_shouldFindAResurrectionInTwoCommits() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null));
        commit(victim(1_000, 1_000, 400));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("lost no experience");
    }

    @Test
    void accept_shouldFindADeathThatTakesNoExperience() {
        commit(victim(1_000, 1_000, 400), thing(Kind.UPDATE, null));

        assertThat(laws.violation()).get().asString().contains("lost no experience");
    }

    @Test
    void accept_shouldFindAThingDoubledOnTheGround() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null), item("another", Kind.INSERT, null));

        assertThat(laws.violation()).get().asString().contains("there are 2 things, not 1");
    }

    @Test
    void accept_shouldFindAThingGoneFromTheGround() {
        commit(victim(900, 1_000, 400), thing(Kind.UPDATE, null));
        commit(thing(Kind.DELETE, null));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("there are 0 things");
    }

    private void commit(RowChange... changes) {
        commit(List.of(), changes);
    }

    private void commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(new Commit(commits, commits, Instant.EPOCH, List.of(changes), marks));
    }

    private static RowChange victim(long experience, long before, int karma) {
        return new RowChange(
                "game.characters",
                Kind.UPDATE,
                Map.of(
                        "id", "1",
                        "name", "victim",
                        "exp", Long.toString(experience),
                        "exp_before_death", Long.toString(before),
                        "karma", Integer.toString(karma)));
    }

    /** @param owner {@code null} on the ground */
    private static RowChange thing(Kind kind, String owner) {
        return item("thing", kind, owner);
    }

    private static RowChange item(String id, Kind kind, String owner) {
        final Map<String, String> columns =
                new HashMap<>(Map.of("id", id, "item_template_id", Integer.toString(THING)));
        columns.put("owner_id", owner);
        return new RowChange("game.items", kind, columns);
    }
}
