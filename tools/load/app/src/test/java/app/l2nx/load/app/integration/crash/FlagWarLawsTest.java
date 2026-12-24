/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class FlagWarLawsTest {
    private static final String BANDIT_STRONGHOLD = "35";
    private static final String OWNER = "owner";
    private static final String FIRST = "first";
    private static final String SECOND = "second";

    private final FlagWarLaws laws = new FlagWarLaws(35);
    private int commits;

    @BeforeEach
    void aWarOneChallengerIsOutOf() {
        commit(
                hall(OWNER, "today", null),
                flag(Kind.INSERT, OWNER),
                flag(Kind.INSERT, FIRST),
                flag(Kind.INSERT, SECOND));
        commit(hall(OWNER, "today", "noon"));
        commit(flag(Kind.DELETE, FIRST));
    }

    @Test
    void accept_shouldCountAnEndThatIsWhole() {
        // After a start the owner takes part again.
        commit(flag(Kind.DELETE, OWNER));
        commit(flag(Kind.INSERT, OWNER));
        assertThat(laws.flags()).containsExactlyInAnyOrder(OWNER, SECOND);

        commit(end(SECOND));

        assertThat(laws.violation()).isEmpty();
        assertThat(List.of(laws.begins(), laws.ends())).containsExactly(1, 1);
        assertThat(laws.owner()).isEqualTo(SECOND);
    }

    @Test
    void accept_shouldTakeAHallThatComesWithItsOwnerAndItsWar() {
        final FlagWarLaws fresh = new FlagWarLaws(Integer.parseInt(BANDIT_STRONGHOLD));

        fresh.accept(Commit.builder()
                .number(1)
                .transactionId(1)
                .marks(List.of())
                .changes(List.of(hall(OWNER, "today", "noon")))
                .build());

        assertThat(fresh.violation()).isEmpty();
        assertThat(fresh.begins()).isEqualTo(1);
    }

    @Test
    void accept_shouldLetTheTestMakeTheWarOlder() {
        commit(hall(OWNER, "today", "morning"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.begins()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("broken")
    void accept_shouldNameTheBrokenLaw(List<RowChange[]> transactions) {
        transactions.forEach(this::commit);

        assertThat(laws.violation()).isPresent();
    }

    static Stream<Named<List<RowChange[]>>> broken() {
        return Stream.of(
                of("a clan that was out is back", new RowChange[] {flag(Kind.INSERT, FIRST)}),
                of("the war begins again", new RowChange[] {hall(OWNER, "today", "one o'clock")}),
                of("a new owner before the end", new RowChange[] {hall(SECOND, "today", "noon")}),
                of("a new owner after the end", end(OWNER), new RowChange[] {hall(SECOND, "in two weeks", null)}),
                of("an end with the old date", new RowChange[] {
                    hall(OWNER, "today", null), flag(Kind.DELETE, OWNER), flag(Kind.DELETE, SECOND)
                }),
                of(
                        "an end that leaves a clan",
                        new RowChange[] {hall(OWNER, "in two weeks", null), flag(Kind.DELETE, OWNER)}));
    }

    private static RowChange[] end(String owner) {
        return new RowChange[] {hall(owner, "in two weeks", null), flag(Kind.DELETE, OWNER), flag(Kind.DELETE, SECOND)};
    }

    private static Named<List<RowChange[]>> of(String name, RowChange[]... transactions) {
        return Named.of(name, List.of(transactions));
    }

    private void commit(RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(List.of())
                .changes(List.of(changes))
                .build());
    }

    private static RowChange hall(String owner, String nextSiegeAt, String siegeBeganAt) {
        return row(
                "game.siegable_clan_hall_states",
                Kind.UPDATE,
                "clan_hall_id",
                BANDIT_STRONGHOLD,
                "owner_clan_id",
                owner,
                "next_siege_at",
                nextSiegeAt,
                "siege_began_at",
                siegeBeganAt);
    }

    private static RowChange flag(Kind kind, String clan) {
        return row("game.siegable_hall_flag_war_attackers", kind, "clan_hall_id", BANDIT_STRONGHOLD, "clan_id", clan);
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
