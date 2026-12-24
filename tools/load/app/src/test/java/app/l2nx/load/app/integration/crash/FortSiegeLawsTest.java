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

class FortSiegeLawsTest {
    private static final String SHANTY = "101";
    private static final String OWNER = "owner";
    private static final String ATTACKER = "attacker";

    private final FortSiegeLaws laws = new FortSiegeLaws(101);
    private int commits;

    @BeforeEach
    void aSiegeWithAFallenGate() {
        commit(fort(OWNER, "today"), registered(Kind.INSERT));
        commit(siege(Kind.INSERT, "noon"), fort(OWNER, null));
        commit(gate(Kind.INSERT), headquarters(Kind.INSERT));
    }

    /** The clans and the date come some passes later, once everybody has been sent out. */
    @Test
    void accept_shouldCountAnEnd_andLetTheNextSiegeCome() {
        commit(siege(Kind.UPDATE, "noon"));
        commit(siege(Kind.DELETE, "noon"), gate(Kind.DELETE), headquarters(Kind.DELETE), fort(ATTACKER, null));
        commit(registered(Kind.DELETE), fort(ATTACKER, "in four hours"));

        assertThat(laws.violation()).isEmpty();
        assertThat(List.of(laws.begins(), laws.ends())).containsExactly(1, 1);
        assertThat(laws.owner()).isEqualTo(ATTACKER);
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
                of("the headquarters do not stand again", new RowChange[] {headquarters(Kind.DELETE)}),
                of("the siege begins again", new RowChange[] {siege(Kind.UPDATE, "one o'clock")}),
                of("a new owner before the end", new RowChange[] {fort(ATTACKER, null)}),
                of(
                        "a new owner after the end",
                        new RowChange[] {siege(Kind.DELETE, "noon"), gate(Kind.DELETE), headquarters(Kind.DELETE)},
                        new RowChange[] {fort(ATTACKER, null)}),
                of(
                        "an end that leaves the gate in ruins",
                        new RowChange[] {siege(Kind.DELETE, "noon"), headquarters(Kind.DELETE)}),
                of("an end that leaves the headquarters", new RowChange[] {siege(Kind.DELETE, "noon"), gate(Kind.DELETE)
                }),
                of("the next siege with the clans of this one", new RowChange[] {
                    siege(Kind.DELETE, "noon"),
                    gate(Kind.DELETE),
                    headquarters(Kind.DELETE),
                    fort(OWNER, "in four hours")
                }));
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

    private static RowChange fort(String owner, String siegeAt) {
        return row("game.fort_states", Kind.UPDATE, "fort_id", SHANTY, "owner_clan_id", owner, "siege_at", siegeAt);
    }

    private static RowChange siege(Kind kind, String beganAt) {
        return row("game.fort_sieges", kind, "fort_id", SHANTY, "began_at", beganAt);
    }

    private static RowChange registered(Kind kind) {
        return row("game.fort_siege_clans", kind, "fort_id", SHANTY, "clan_id", ATTACKER);
    }

    private static RowChange headquarters(Kind kind) {
        return row(
                "game.fort_siege_headquarters",
                kind,
                "fort_id",
                SHANTY,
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
        return row("game.fort_siege_ruins", kind, "fort_id", SHANTY, "door_id", "7");
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
