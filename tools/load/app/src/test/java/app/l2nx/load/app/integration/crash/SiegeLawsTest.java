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

class SiegeLawsTest {
    private static final String GIRAN = "3";
    private static final String OWNER = "owner";
    private static final String ATTACKER = "attacker";

    private final SiegeLaws laws = new SiegeLaws(3);
    private int commits;

    @BeforeEach
    void aSiegeWithAFallenGate() {
        commit(clan(OWNER, 100), clan(ATTACKER, 50), castle(OWNER, "today"), registered(Kind.INSERT));
        commit(siege(Kind.INSERT));
        commit(gate(Kind.INSERT), headquarters(Kind.INSERT));
    }

    @Test
    void accept_shouldCountAnEndThatIsWhole() {
        assertThat(laws.hasBegun()).isTrue();
        assertThat(laws.ruins()).containsExactly("DOOR 7");

        commit(end());

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.ends()).isEqualTo(1);
    }

    @Test
    void accept_shouldTakeACastleWithItsGatesWhole() {
        commit(castle(ATTACKER, "today"), gate(Kind.DELETE), headquarters(Kind.DELETE));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.newOwners()).isEqualTo(1);

        commit(gate(Kind.INSERT));
        commit(gate(Kind.DELETE));

        assertThat(laws.violation()).isPresent();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("broken")
    void accept_shouldNameTheBrokenLaw(List<RowChange[]> transactions) {
        transactions.forEach(this::commit);

        assertThat(laws.violation()).isPresent();
    }

    static Stream<Named<List<RowChange[]>>> broken() {
        return Stream.of(
                of("the gate stands again", new RowChange[] {gate(Kind.DELETE)}),
                of(
                        "a castle taken before its gates",
                        new RowChange[] {castle(ATTACKER, "today"), headquarters(Kind.DELETE)},
                        new RowChange[] {gate(Kind.DELETE)}),
                of(
                        "a castle taken after its gates and headquarters are gone",
                        new RowChange[] {gate(Kind.DELETE), headquarters(Kind.DELETE)},
                        new RowChange[] {castle(ATTACKER, "today")}),
                of("the headquarters do not stand again", new RowChange[] {headquarters(Kind.DELETE)}),
                of("an end that leaves the headquarters", new RowChange[] {
                    siege(Kind.DELETE),
                    clan(OWNER, 200),
                    castle(OWNER, "in two weeks"),
                    registered(Kind.DELETE),
                    gate(Kind.DELETE)
                }),
                of("a reward before the end", new RowChange[] {clan(OWNER, 200)}),
                of("an end without a reward", new RowChange[] {
                    siege(Kind.DELETE),
                    castle(OWNER, "in two weeks"),
                    registered(Kind.DELETE),
                    gate(Kind.DELETE),
                    headquarters(Kind.DELETE)
                }),
                of("an end with the old date", new RowChange[] {
                    siege(Kind.DELETE),
                    clan(OWNER, 200),
                    registered(Kind.DELETE),
                    gate(Kind.DELETE),
                    headquarters(Kind.DELETE)
                }),
                of("an end that leaves the clans", new RowChange[] {
                    siege(Kind.DELETE),
                    clan(OWNER, 200),
                    castle(OWNER, "in two weeks"),
                    gate(Kind.DELETE),
                    headquarters(Kind.DELETE)
                }),
                of("a second reward", end(), new RowChange[] {clan(OWNER, 300)}));
    }

    private static RowChange[] end() {
        return new RowChange[] {
            siege(Kind.DELETE),
            clan(OWNER, 200),
            castle(OWNER, "in two weeks"),
            registered(Kind.DELETE),
            gate(Kind.DELETE),
            headquarters(Kind.DELETE)
        };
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

    private static RowChange clan(String id, int points) {
        return row(
                "game.clans",
                Kind.UPDATE,
                "id",
                id,
                "reputation_score",
                String.valueOf(points),
                "blood_alliance_count",
                "0");
    }

    private static RowChange castle(String owner, String siegeAt) {
        return row("game.castle_states", Kind.UPDATE, "castle_id", GIRAN, "owner_clan_id", owner, "siege_at", siegeAt);
    }

    private static RowChange siege(Kind kind) {
        return row("game.castle_sieges", kind, "castle_id", GIRAN, "first_owner_clan_id", OWNER);
    }

    private static RowChange registered(Kind kind) {
        return row("game.castle_siege_clans", kind, "castle_id", GIRAN, "clan_id", ATTACKER);
    }

    private static RowChange headquarters(Kind kind) {
        return row(
                "game.castle_siege_headquarters",
                kind,
                "castle_id",
                GIRAN,
                "clan_id",
                ATTACKER,
                "x",
                "1",
                "y",
                "2",
                "z",
                "3");
    }

    private static RowChange gate(Kind kind) {
        return row("game.castle_siege_ruins", kind, "castle_id", GIRAN, "structure", "DOOR", "structure_id", "7");
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
