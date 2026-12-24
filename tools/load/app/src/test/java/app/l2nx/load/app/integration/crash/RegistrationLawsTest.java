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

class RegistrationLawsTest {
    private static final int FORT = 118;
    private static final int HALL = 63;
    private static final long ADENA = 1_000_000;

    private final RegistrationLaws laws = new RegistrationLaws("ann", FORT, "ben", HALL);
    private int commits;

    @BeforeEach
    void twoLeaders() {
        commit(
                List.of(StreamMark.REGISTRANTS_STORED),
                row("game.characters", Kind.INSERT, Map.of("id", "1", "name", "ann")),
                row("game.characters", Kind.INSERT, Map.of("id", "2", "name", "ben")),
                row("game.clans", Kind.INSERT, Map.of("id", "a", "leader_character_id", "1")),
                row("game.clans", Kind.INSERT, Map.of("id", "b", "leader_character_id", "2")),
                adena(ADENA),
                certificates(1));
    }

    @Test
    void accept_shouldTakeBothRegistrations_forTheirPrices() {
        commit(adena(ADENA - RegistrationLaws.PRICE_OF_A_FORTRESS), date(), atTheFortress(Kind.INSERT));
        commit(certificates(0), atTheHall(), flag());

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.registered()).containsExactlyInAnyOrder("ann", "ben");
    }

    @Test
    void accept_shouldRefuseAPrice_withoutTheRegistration() {
        commit(adena(ADENA - RegistrationLaws.PRICE_OF_A_FORTRESS), date());

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARegistration_withoutItsPrice() {
        commit(atTheHall(), flag());

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARegistration_withoutTheDate() {
        commit(adena(ADENA - RegistrationLaws.PRICE_OF_A_FORTRESS), atTheFortress(Kind.INSERT));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARegistration_withoutTheFlag() {
        commit(certificates(0), atTheHall());

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseTheEndOfARegistration() {
        commit(adena(ADENA - RegistrationLaws.PRICE_OF_A_FORTRESS), date(), atTheFortress(Kind.INSERT));
        commit(atTheFortress(Kind.DELETE));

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

    private static RowChange adena(long count) {
        return item("1", SeededItems.ADENA, count);
    }

    private static RowChange certificates(long count) {
        return item("2", RegistrationLaws.CERTIFICATE, count);
    }

    private static RowChange item(String owner, int templateId, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "of " + owner,
                        "owner_id",
                        owner,
                        "item_template_id",
                        String.valueOf(templateId),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange date() {
        return row(
                "game.fort_states",
                Kind.UPDATE,
                Map.of("fort_id", String.valueOf(FORT), "siege_at", "2026-12-24 15:00:00+00"));
    }

    private static RowChange atTheFortress(Kind kind) {
        return row("game.fort_siege_clans", kind, Map.of("fort_id", String.valueOf(FORT), "clan_id", "a"));
    }

    private static RowChange atTheHall() {
        return row(
                "game.clan_hall_siege_attackers",
                Kind.INSERT,
                Map.of("clan_hall_id", String.valueOf(HALL), "clan_id", "b"));
    }

    private static RowChange flag() {
        return row(
                "game.siegable_hall_flag_war_attackers",
                Kind.INSERT,
                Map.of("clan_hall_id", String.valueOf(HALL), "clan_id", "b"));
    }

    private static RowChange row(String table, Kind kind, Map<String, String> columns) {
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
