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

class TerritoryLawsTest {
    private static final int DION = 82;

    private final TerritoryLaws laws = new TerritoryLaws();
    private int commits;

    /** What was counted in the war before goes with the begin of this one. */
    @BeforeEach
    void aWarWithAFallenGate() {
        commit(war(Kind.INSERT, "last week", "OVER"), war(Kind.INSERT, "today", "PLANNED"));
        commit(state(9, 2, true, "{0,4}"), registered(Kind.INSERT));
        commit(war(Kind.DELETE, "last week", null), war(Kind.UPDATE, "today", "UNDER_WAY"), state(0, 0, false, "{}"));
        commit(gate(Kind.INSERT), outpost(Kind.INSERT), state(3, 1, true, "{1,2}"));
    }

    @Test
    void accept_shouldCountAnEndThatIsWhole() {
        assertThat(laws.hasBegun()).isTrue();
        assertThat(laws.ruins()).containsExactly("20230003");
        assertThat(laws.isWithoutCatapult(DION)).isTrue();
        assertThat(laws.npcKills(DION)).isEqualTo(3);

        commit(end());

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.ends()).isEqualTo(1);
    }

    @Test
    void accept_shouldLetTheHourOfTheWarBeMoved() {
        commit(war(Kind.UPDATE, "two hours ago", "UNDER_WAY"));
        commit(end("two hours ago"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.ends()).isEqualTo(1);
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
                of("the catapult stands again", new RowChange[] {state(3, 1, false, "{1,2}")}),
                of("the outpost does not stand again", new RowChange[] {outpost(Kind.DELETE)}),
                of("fewer kills", new RowChange[] {state(0, 1, true, "{1,2}")}),
                of("fewer wards", new RowChange[] {state(3, 0, true, "{1,2}")}),
                of("an NPC stands again", new RowChange[] {state(4, 1, true, "{1,3}")}),
                of("an end that plans no war", new RowChange[] {
                    war(Kind.UPDATE, "today", "OVER"), registered(Kind.DELETE), gate(Kind.DELETE), outpost(Kind.DELETE)
                }),
                of("an end that leaves the clans", new RowChange[] {
                    war(Kind.UPDATE, "today", "OVER"),
                    war(Kind.INSERT, "in two weeks", "PLANNED"),
                    gate(Kind.DELETE),
                    outpost(Kind.DELETE)
                }),
                of("a war that begins twice", end(), new RowChange[] {war(Kind.UPDATE, "today", "UNDER_WAY")}));
    }

    private static RowChange[] end() {
        return end("today");
    }

    private static RowChange[] end(String war) {
        return new RowChange[] {
            war(Kind.UPDATE, war, "OVER"),
            war(Kind.INSERT, "in two weeks", "PLANNED"),
            registered(Kind.DELETE),
            gate(Kind.DELETE),
            outpost(Kind.DELETE)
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

    private static RowChange war(Kind kind, String at, String course) {
        return row("game.territory_wars", kind, "begins_at", at, "course", course);
    }

    private static RowChange state(int npcKills, int wards, boolean catapultDestroyed, String fallenNpcs) {
        return row(
                "game.territory_states",
                Kind.UPDATE,
                "territory_id",
                String.valueOf(DION),
                "npc_kill_count",
                String.valueOf(npcKills),
                "captured_ward_count",
                String.valueOf(wards),
                "catapult_destroyed",
                String.valueOf(catapultDestroyed),
                "fallen_npcs",
                fallenNpcs);
    }

    private static RowChange registered(Kind kind) {
        return row("game.territory_registrations", kind, "castle_id", "2", "registrant_id", "clan");
    }

    private static RowChange gate(Kind kind) {
        return row("game.territory_war_ruins", kind, "door_id", "20230003");
    }

    private static RowChange outpost(Kind kind) {
        return row("game.territory_war_headquarters", kind, "clan_id", "clan", "outpost", "true");
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
