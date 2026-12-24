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
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class SmithLawsTest {
    private static final long ADENA = 10_000_000;
    private static final long SP = 10_000_000;

    private final SmithLaws laws = new SmithLaws("smith");
    private int commits;

    /** The weapon 7 is augmented, the weapon 8 is plain. */
    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.SMITH_STORED),
                character(SP),
                skill(SmithLaws.PLAIN_LEVEL),
                item("7", SmithLaws.WEAPON, 1),
                item("8", SmithLaws.WEAPON, 1),
                augmentation(Kind.INSERT, "7", 5),
                stones(10),
                gemstones(250),
                books(10),
                untrainBooks(10),
                adena(ADENA));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("whole")
    void accept_shouldTakeWhatTheDeedsLeadTo(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).isEmpty();
    }

    static Stream<Named<RowChange[]>> whole() {
        return Stream.of(
                of("an augmentation", stones(9), gemstones(225), augmentation(Kind.INSERT, "8", 6)),
                of("a removal", augmentation(Kind.DELETE, "7", 5), adena(ADENA - 480_000)),
                of(
                        "a removal and another augmentation",
                        augmentation(Kind.UPDATE, "7", 6),
                        stones(9),
                        gemstones(225),
                        adena(ADENA - 480_000)),
                of("an enchant", skill(101), books(9), character(SP - 1_036_764), adena(ADENA - 133_650)),
                of("an enchant that failed", books(9), character(SP - 1_036_764), adena(ADENA - 133_650)),
                of(
                        "an enchant and back",
                        books(9),
                        untrainBooks(9),
                        character(SP - 1_036_764 + 829_411),
                        adena(ADENA - 2 * 133_650)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("halves")
    void accept_shouldNameTheHalf(RowChange[] changes) {
        commit(List.of(), changes);

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 (transaction 2): nothing the smith does");
    }

    static Stream<Named<RowChange[]>> halves() {
        return Stream.of(
                of("an augmentation for nothing", augmentation(Kind.INSERT, "8", 6)),
                of("a stone and gemstones for nothing", stones(9), gemstones(225)),
                of("an augmentation without its gemstones", stones(9), augmentation(Kind.INSERT, "8", 6)),
                of("a removal for nothing", augmentation(Kind.DELETE, "7", 5)),
                of("a fee for nothing", adena(ADENA - 480_000)),
                of("other options for nothing", augmentation(Kind.UPDATE, "7", 6)),
                of("an enchant for nothing", skill(101)),
                of("an enchant without its SP", skill(101), books(9), adena(ADENA - 133_650)),
                of("SP for nothing", character(SP - 1_036_764)),
                of("a skill that is gone", skill(1), books(9), character(SP - 1_036_764), adena(ADENA - 133_650)),
                of("a weapon that is gone", row("game.items", Kind.DELETE, "id", "8")));
    }

    @Test
    void accept_shouldKeepTheStacksFromTheOtherLaws() {
        final RowChange weapon = item("8", SmithLaws.WEAPON, 1);

        assertThat(commit(List.of(), adena(ADENA), weapon).changes()).containsExactly(weapon);
    }

    private static Named<RowChange[]> of(String name, RowChange... changes) {
        return Named.of(name, changes);
    }

    private Commit commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        return laws.accept(new Commit(commits, commits, Instant.EPOCH, List.of(changes), marks));
    }

    private static RowChange character(long sp) {
        return row("game.characters", Kind.UPDATE, "id", "1", "name", "smith", "sp", String.valueOf(sp));
    }

    private static RowChange skill(int level) {
        return row(
                "game.character_skills",
                Kind.UPDATE,
                "character_id",
                "1",
                "skill_id",
                "261",
                "skill_level",
                String.valueOf(level));
    }

    private static RowChange augmentation(Kind kind, String weapon, int options) {
        return row("game.item_augmentations", kind, "item_id", weapon, "augmentation_id", String.valueOf(options));
    }

    private static RowChange stones(long count) {
        return item("20", SmithLaws.LIFE_STONE, count);
    }

    private static RowChange gemstones(long count) {
        return item("21", SmithLaws.GEMSTONE, count);
    }

    private static RowChange books(long count) {
        return item("22", SmithLaws.BOOK, count);
    }

    private static RowChange untrainBooks(long count) {
        return item("23", SmithLaws.UNTRAIN_BOOK, count);
    }

    private static RowChange adena(long count) {
        return item("24", SeededItems.ADENA, count);
    }

    private static RowChange item(String id, int templateId, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                id,
                "owner_id",
                "1",
                "item_template_id",
                String.valueOf(templateId),
                "count",
                String.valueOf(count));
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> row = new HashMap<>();
        for (int column = 0; column < columns.length; column += 2) {
            row.put(columns[column], columns[column + 1]);
        }
        return new RowChange(table, kind, row);
    }
}
