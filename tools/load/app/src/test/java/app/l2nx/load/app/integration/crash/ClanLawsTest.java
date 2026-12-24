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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClanLawsTest {
    private final ClanLaws laws = new ClanLaws();
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.LEADER_STORED),
                leader(5_000_000, 10_000),
                clan(4, 100_000),
                item(ClanLaws.SEAL_OF_ASPIRATION, 1),
                item(ClanLaws.BLOOD_OATH, 1_000),
                item(ClanLaws.AIRSHIP_LICENCE, 1));
    }

    @Test
    void accept_shouldTakeLevels_paidByTheLeaderAndTheClan() {
        commit(leader(2_500_000, 10_000), clan(5, 100_000), gone(ClanLaws.SEAL_OF_ASPIRATION));
        commit(clan(7, 85_000));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.growths()).isEqualTo(3);
    }

    @Test
    void accept_shouldTakeReputation_forOathsAndFame() {
        commit(clan(4, 100_400), item(ClanLaws.BLOOD_OATH, 980));
        commit(clan(4, 100_450), leader(5_000_000, 9_000));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeALevelAndExchanges_inOneCommit() {
        commit(leader(2_500_000, 10_000), clan(5, 100_000), gone(ClanLaws.SEAL_OF_ASPIRATION));
        commit(clan(6, 95_200), item(ClanLaws.BLOOD_OATH, 990));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeAnAirship_forItsLicence() {
        commit(gone(ClanLaws.AIRSHIP_LICENCE), airship());

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseAnAirshipWhoseLicenceIsStillThere() {
        commit(airship());

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseALicenceThatBringsNoAirship() {
        commit(gone(ClanLaws.AIRSHIP_LICENCE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseALevelWithoutItsPrice() {
        commit(clan(5, 100_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPriceWithoutTheLevel() {
        commit(leader(2_500_000, 10_000), gone(ClanLaws.SEAL_OF_ASPIRATION));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseOathsThatBringNothing() {
        commit(item(ClanLaws.BLOOD_OATH, 990));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseReputationNobodyPaidFor() {
        commit(clan(4, 100_050));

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

    private static RowChange leader(long sp, long fame) {
        return row(
                "game.characters",
                Kind.UPDATE,
                "id",
                "1",
                "name",
                ClanClient.NAME,
                "sp",
                Long.toString(sp),
                "fame",
                Long.toString(fame));
    }

    private static RowChange clan(int level, long reputation) {
        return row(
                "game.clans",
                Kind.UPDATE,
                "id",
                "a",
                "leader_character_id",
                "1",
                "clan_level",
                String.valueOf(level),
                "reputation_score",
                Long.toString(reputation));
    }

    private static RowChange airship() {
        return row("game.airships", Kind.INSERT, "clan_id", "a", "fuel", "600");
    }

    private static RowChange item(int template, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                "item-" + template,
                "owner_id",
                "1",
                "item_template_id",
                String.valueOf(template),
                "count",
                Long.toString(count));
    }

    private static RowChange gone(int template) {
        return row("game.items", Kind.DELETE, "id", "item-" + template);
    }

    private static RowChange row(String table, Kind kind, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
