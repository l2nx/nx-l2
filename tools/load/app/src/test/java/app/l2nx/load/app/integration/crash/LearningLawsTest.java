/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.SkillLevel;
import app.l2nx.load.app.integration.crash.model.SkillPrice;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LearningLawsTest {
    private static final int SWORDS = 257;
    private static final int BOOK_SKILL = 1405;
    private static final int CLAN_BODY = 370;
    private static final int BOOK = 8_618;
    private static final int EGG = 9_816;

    private final LearningLaws laws = new LearningLaws(
            "learner",
            new SkillPrices(Map.of(
                    new SkillLevel(SWORDS, 1), new SkillPrice(100, Map.of()),
                    new SkillLevel(SWORDS, 2), new SkillPrice(250, Map.of()),
                    new SkillLevel(BOOK_SKILL, 1), new SkillPrice(0, Map.of(BOOK, 1L)))),
            new SkillPrices(Map.of(
                    new SkillLevel(CLAN_BODY, 1), new SkillPrice(1_500, Map.of(EGG, 10L)),
                    new SkillLevel(CLAN_BODY, 2), new SkillPrice(2_000, Map.of(EGG, 5L)))));
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.LEARNER_STORED),
                sp(1_000),
                reputation(5_000),
                item(Kind.INSERT, "book", BOOK, 1),
                item(Kind.INSERT, "eggs", EGG, 30));
    }

    @Test
    void accept_shouldTakeEveryLevelForItsPrice() {
        commit(sp(900), skill(Kind.INSERT, SWORDS, 1));
        commit(sp(650), skill(Kind.UPDATE, SWORDS, 2));
        commit(item(Kind.DELETE, "book", BOOK, 1), skill(Kind.INSERT, BOOK_SKILL, 1));
        commit(reputation(3_500), item(Kind.UPDATE, "eggs", EGG, 20), clanSkill());
        commit(reputation(1_500), item(Kind.UPDATE, "eggs", EGG, 15), clanSkill("clan", Kind.UPDATE, 2));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeALevelThatCostsNothing_andWhatOthersDo() {
        commit(
                skill(Kind.INSERT, 194, 1),
                row("game.characters", Kind.UPDATE, "id", "2", "name", "somebody", "sp", "0"),
                row("game.clans", Kind.UPDATE, "id", "other", "leader_character_id", "2", "reputation_score", "0"));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldNotCountWhatLiesOnTheGround() {
        commit(row(
                "game.items", Kind.INSERT, "id", "lost", "owner_id", null, "item_template_id", "8618", "count", "1"));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldNotCountTheSkillsAndItemsOfOthers() {
        commit(
                row(
                        "game.character_skills",
                        Kind.INSERT,
                        "character_id",
                        "2",
                        "skill_id",
                        Integer.toString(SWORDS),
                        "skill_level",
                        "1"),
                row(
                        "game.items",
                        Kind.INSERT,
                        "id",
                        "theirs",
                        "owner_id",
                        "2",
                        "item_template_id",
                        Integer.toString(EGG),
                        "count",
                        "3"),
                clanSkill("other", Kind.INSERT, 1));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldFindASkillLostTogetherWithItsPrice() {
        commit(sp(650), skill(Kind.INSERT, SWORDS, 2));
        commit(sp(900), skill(Kind.UPDATE, SWORDS, 1));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("level=2] became SkillLevel");
    }

    @Test
    void accept_shouldFindAClanSkillLostTogetherWithItsPrice() {
        commit(reputation(3_500), item(Kind.UPDATE, "eggs", EGG, 20), clanSkill());
        commit(
                reputation(5_000),
                item(Kind.UPDATE, "eggs", EGG, 30),
                row("game.clan_skills", Kind.DELETE, "id", "clan's"));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("became null");
    }

    @Test
    void accept_shouldTakeAReinforcedOrderForItsPrice() {
        commit(order("clan", 1001, false), order("clan", 1002, false), order("other", 1001, true));
        commit(reputation(0), order("clan", 1002, true));

        assertThat(laws.violation()).isEmpty();
    }

    @ParameterizedTest(name = "reputation left {0}, reinforced {1}")
    @CsvSource({"0, false", "5000, true", "-5000, true"})
    void accept_shouldFindAReinforcement_thatIsNotPaidForOnce(long left, boolean reinforced) {
        commit(reputation(left), order("clan", 1001, reinforced));

        assertThat(laws.violation()).get().asString().contains("reputation of the clan: 5000 at the beginning");
    }

    @Test
    void accept_shouldFindAReinforcementLostTogetherWithItsPrice() {
        commit(reputation(0), order("clan", 1001, true));
        commit(reputation(5_000), order("clan", 1001, false));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("order 1001 is gone");
    }

    @Test
    void accept_shouldFindABookThatOnlyLostItsOwner() {
        commit(row(
                "game.items",
                Kind.UPDATE,
                "id",
                "book",
                "owner_id",
                null,
                "item_template_id",
                Integer.toString(BOOK),
                "count",
                "1"));

        assertThat(laws.violation()).get().asString().contains("item 8618: 1 at the beginning, 0");
    }

    @Test
    void accept_shouldFindASkillWithoutItsPrice() {
        commit(skill(Kind.INSERT, SWORDS, 2));

        assertThat(laws.violation()).get().asString().contains("SP: 1000 at the beginning, 1350");
    }

    @Test
    void accept_shouldFindAPriceWithoutItsSkill() {
        commit(sp(900));

        assertThat(laws.violation()).get().asString().contains("SP: 1000 at the beginning, 900");
    }

    @Test
    void accept_shouldFindABookWithoutItsSkill() {
        commit(item(Kind.DELETE, "book", BOOK, 1));

        assertThat(laws.violation()).get().asString().contains("item 8618: 1 at the beginning, 0");
    }

    @Test
    void accept_shouldFindAClanSkill_thatOnlyOneOfTheTwoHasPaid() {
        commit(reputation(3_500), clanSkill());

        assertThat(laws.violation())
                .get()
                .asString()
                .contains("item 9816: 30 at the beginning, 40")
                .doesNotContain("reputation of the clan");
    }

    @Test
    void accept_shouldFindReputationTakenInACommitOfItsOwn() {
        commit(reputation(3_500), item(Kind.UPDATE, "eggs", EGG, 20));
        commit(clanSkill());

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 ");
    }

    private void commit(RowChange... changes) {
        commit(List.of(), changes);
    }

    private void commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .changes(List.of(changes))
                .marks(marks)
                .build());
    }

    private static RowChange sp(long sp) {
        return row("game.characters", Kind.UPDATE, "id", "1", "name", "learner", "sp", Long.toString(sp));
    }

    private static RowChange reputation(long points) {
        return row(
                "game.clans",
                Kind.UPDATE,
                "id",
                "clan",
                "leader_character_id",
                "1",
                "reputation_score",
                Long.toString(points));
    }

    private static RowChange skill(Kind kind, int id, int level) {
        return row(
                "game.character_skills",
                kind,
                "character_id",
                "1",
                "class_index",
                "0",
                "skill_id",
                Integer.toString(id),
                "skill_level",
                Integer.toString(level));
    }

    private static RowChange clanSkill() {
        return clanSkill("clan", Kind.INSERT, 1);
    }

    private static RowChange clanSkill(String clan, Kind kind, int level) {
        return row(
                "game.clan_skills",
                kind,
                "id",
                clan + "'s",
                "clan_id",
                clan,
                "skill_id",
                Integer.toString(CLAN_BODY),
                "skill_level",
                Integer.toString(level));
    }

    private static RowChange order(String clan, int type, boolean reinforced) {
        return row(
                "game.clan_subpledges",
                Kind.UPDATE,
                "clan_id",
                clan,
                "pledge_type",
                Integer.toString(type),
                "reinforced",
                Boolean.toString(reinforced));
    }

    private static RowChange item(Kind kind, String id, int template, long count) {
        return row(
                "game.items",
                kind,
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                Integer.toString(template),
                "count",
                Long.toString(count));
    }

    static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
