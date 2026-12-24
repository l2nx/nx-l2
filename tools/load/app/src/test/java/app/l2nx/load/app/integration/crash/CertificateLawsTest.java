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

class CertificateLawsTest {
    private static final String FIRST = "65-1";
    private static final String SECOND = "70-1";

    private final CertificateLaws laws = new CertificateLaws();
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.CERTIFIED_STORED),
                row("game.characters", "id", "1", "name", CertificateClient.NAME),
                adena(100_000_000));
    }

    @Test
    void accept_shouldTakeABookAndItsSkill_whenTheRecordGoesWithThem() {
        commit(book("b", 1), record(FIRST, "b"));
        commit(book("b", 2), record(SECOND, "b"));
        commit(book("b", 1), record(FIRST, "631;"), skill(631, 1));
        commit(gone(book("b", 1)), record(SECOND, "631;"), skill(631, 2));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.skills()).isEqualTo(2);
    }

    @Test
    void accept_shouldTakeACancellation_thatEndsBooksAndSkills() {
        commit(book("b", 1), record(FIRST, "631;"), record(SECOND, "b"), skill(631, 1));
        commit(
                adena(90_000_000),
                gone(book("b", 1)),
                gone(skill(631, 1)),
                gone(record(FIRST, "631;")),
                gone(record(SECOND, "b")));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.cancellations()).isEqualTo(1);
    }

    @Test
    void accept_shouldRefuseABookWithoutARecord() {
        commit(book("b", 1));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARecordWithoutItsBook() {
        commit(record(FIRST, "b"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseASkill_whenTheBookStays() {
        commit(book("b", 1), record(FIRST, "b"));
        commit(record(FIRST, "631;"), skill(631, 1));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseABookGivenForNothing() {
        commit(book("b", 1), record(FIRST, "b"));
        commit(gone(book("b", 1)), record(FIRST, "631;"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseASkillOfAnotherBook() {
        commit(book("b", 1), record(FIRST, "b"));
        commit(gone(book("b", 1)), record(FIRST, "799;"), skill(799, 1));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseACancellationNobodyPaidFor() {
        commit(record(FIRST, "631;"), skill(631, 1));
        commit(gone(record(FIRST, "631;")), gone(skill(631, 1)));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseACancellation_thatLeavesASkill() {
        commit(record(FIRST, "631;"), skill(631, 1));
        commit(adena(90_000_000), gone(record(FIRST, "631;")));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAdenaThatPaysForNoCancellation() {
        commit(adena(99_000_000));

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
        return item("adena", SeededItems.ADENA, count);
    }

    private static RowChange book(String id, long count) {
        return item(id, CertificateLaws.EMERGENT, count);
    }

    private static RowChange item(String id, int template, long count) {
        return row(
                "game.items",
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                String.valueOf(template),
                "count",
                Long.toString(count));
    }

    private static RowChange record(String certificate, String proof) {
        final String[] key = certificate.split("-");
        final boolean skill = CertificateLaws.isASkill(proof);
        return row(
                "game.character_certificates",
                "character_id",
                "1",
                "certificate_level",
                key[0],
                "class_index",
                key[1],
                "item_id",
                skill ? null : proof,
                "skill_id",
                skill ? String.valueOf(CertificateLaws.skill(proof)) : null);
    }

    private static RowChange skill(int skill, int level) {
        return row(
                "game.character_skills",
                "character_id",
                "1",
                "class_index",
                "0",
                "skill_id",
                String.valueOf(skill),
                "skill_level",
                String.valueOf(level));
    }

    private static RowChange gone(RowChange change) {
        return change.toBuilder().kind(Kind.DELETE).build();
    }

    private static RowChange row(String table, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder()
                .table(table)
                .kind(Kind.UPDATE)
                .columns(columns)
                .build();
    }
}
