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
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class SubclassLawsTest {
    private static final int DUELIST = 88;
    private static final int PALADIN = 5;
    private static final int HAWKEYE = 9;
    private static final int SWORD_SKILL = 1;
    private static final int SHIELD_SKILL = 2;
    private static final int BOW_SKILL = 3;

    private final SubclassLaws laws = new SubclassLaws(
            "changing",
            new ClassTrees(Map.of(
                    DUELIST, Set.of(SWORD_SKILL),
                    PALADIN, Set.of(SHIELD_SKILL),
                    HAWKEYE, Set.of(BOW_SKILL))));
    private int commits;

    /** Plays a paladin at the index 2, with a cardinal at the index 1. */
    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.CLASSES_STORED),
                character(PALADIN, 76),
                subclass(Kind.INSERT, 1, SubclassLaws.CARDINAL),
                subclass(Kind.INSERT, 2, PALADIN),
                skill(Kind.INSERT, 2, SHIELD_SKILL),
                shortcut(Kind.INSERT, 2, PALADIN),
                pomander(Kind.INSERT),
                pomanderGiven(Kind.INSERT));
    }

    @Test
    void accept_shouldTakeAChangeAndAReplacement_thatAreWhole() {
        commit(character(DUELIST, 76));
        commit(
                character(HAWKEYE, 76),
                subclass(Kind.UPDATE, 1, HAWKEYE),
                skill(Kind.INSERT, 1, BOW_SKILL),
                pomander(Kind.DELETE),
                pomanderGiven(Kind.DELETE));
        commit(
                character(DUELIST, 76),
                subclass(Kind.DELETE, 2, PALADIN),
                skill(Kind.DELETE, 2, SHIELD_SKILL),
                shortcut(Kind.DELETE, 2, PALADIN));

        assertThat(laws.violation()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halves")
    void accept_shouldNameTheHalf(RowChange[] changes) {
        commit(changes);

        assertThat(laws.violation()).isPresent();
    }

    static Stream<Named<RowChange[]>> halves() {
        return Stream.of(
                half("a class in play that is not there", character(HAWKEYE, 76)),
                half("the level of a subclass on the base class", character(PALADIN, 40)),
                half(
                        "the new class with the skills of the old one",
                        character(HAWKEYE, 76),
                        subclass(Kind.UPDATE, 2, HAWKEYE),
                        shortcut(Kind.DELETE, 2, PALADIN),
                        skill(Kind.INSERT, 2, BOW_SKILL)),
                half(
                        "the new class with the shortcut of the old one",
                        character(HAWKEYE, 76),
                        subclass(Kind.UPDATE, 2, HAWKEYE),
                        skill(Kind.DELETE, 2, SHIELD_SKILL),
                        skill(Kind.INSERT, 2, BOW_SKILL)),
                half(
                        "the new class without skills",
                        character(HAWKEYE, 76),
                        subclass(Kind.UPDATE, 2, HAWKEYE),
                        skill(Kind.DELETE, 2, SHIELD_SKILL),
                        shortcut(Kind.DELETE, 2, PALADIN)),
                half("skills without their class", skill(Kind.INSERT, 3, BOW_SKILL)),
                half(
                        "the item of a class that is gone",
                        subclass(Kind.UPDATE, 1, HAWKEYE),
                        skill(Kind.INSERT, 1, BOW_SKILL),
                        pomanderGiven(Kind.DELETE)),
                half(
                        "the note of a class that is gone",
                        subclass(Kind.UPDATE, 1, HAWKEYE),
                        skill(Kind.INSERT, 1, BOW_SKILL),
                        pomander(Kind.DELETE)),
                half("a class without the item it was given", pomander(Kind.DELETE)));
    }

    private static Named<RowChange[]> half(String name, RowChange... changes) {
        return Named.of(name, changes);
    }

    @Test
    void accept_shouldNotLookAtOthers() {
        commit(row(
                "game.character_skills",
                Kind.INSERT,
                "character_id",
                "2",
                "class_index",
                "0",
                "skill_id",
                "99",
                "skill_level",
                "1"));

        assertThat(laws.violation()).isEmpty();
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

    private static RowChange character(int classId, int level) {
        return row(
                "game.characters",
                Kind.UPDATE,
                "id",
                "1",
                "name",
                "changing",
                "class_id",
                Integer.toString(classId),
                "base_class_id",
                Integer.toString(DUELIST),
                "character_level",
                Integer.toString(level),
                "exp",
                "0",
                "sp",
                "0");
    }

    private static RowChange subclass(Kind kind, int classIndex, int classId) {
        return row(
                "game.character_subclasses",
                kind,
                "character_id",
                "1",
                "class_index",
                Integer.toString(classIndex),
                "class_id",
                Integer.toString(classId));
    }

    private static RowChange skill(Kind kind, int classIndex, int skillId) {
        return row(
                "game.character_skills",
                kind,
                "character_id",
                "1",
                "class_index",
                Integer.toString(classIndex),
                "skill_id",
                Integer.toString(skillId),
                "skill_level",
                "1");
    }

    private static RowChange shortcut(Kind kind, int classIndex, int classId) {
        return row(
                "game.character_shortcuts",
                kind,
                "character_id",
                "1",
                "class_index",
                Integer.toString(classIndex),
                "page",
                "0",
                "slot",
                "0",
                "target_id",
                Integer.toString(classId));
    }

    private static RowChange pomander(Kind kind) {
        return row(
                "game.items",
                kind,
                "id",
                "pomander",
                "owner_id",
                "1",
                "item_template_id",
                Integer.toString(SubclassLaws.POMANDER));
    }

    private static RowChange pomanderGiven(Kind kind) {
        return row(
                "game.character_variables",
                kind,
                "character_id",
                "1",
                "name",
                SubclassLaws.POMANDER_GIVEN,
                "content",
                "true");
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> row = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            row.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(row).build();
    }
}
