/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class AggregatePartTest {
    private final Map<String, Integer> memory = new HashMap<>(Map.of("a", 1, "b", 2));
    private final AggregatePart<String, Integer> part = new AggregatePart<>(
            "test_rows", Map.of("a", 1, "b", 2), () -> Map.copyOf(memory), new NoWrites<>(), held -> Map.of());

    private static class NoWrites<R> implements PartWriter<R> {
        @Override
        public List<R> insert(List<R> rows) {
            return rows;
        }

        @Override
        public List<R> update(List<R> rows) {
            return rows;
        }

        @Override
        public void delete(Collection<R> rows) {}
    }

    @Nested
    class Changes {
        @Test
        void changes_shouldBeEmpty_whenCurrentEqualsLoaded() {
            assertThat(part.changes().isEmpty()).isTrue();
        }

        @Test
        void changes_shouldRepeat_whenNotCommitted() {
            memory.put("a", 5);
            memory.remove("b");

            final RowChanges<String, Integer> first = part.changes();
            final RowChanges<String, Integer> second = part.changes();

            assertThat(second).isEqualTo(first);
            assertThat(second.updates()).isEqualTo(Map.of("a", 5));
            assertThat(second.deletes()).isEqualTo(Map.of("b", 2));
        }
    }

    @Nested
    class Upsert {
        @Test
        void upsert_shouldHandTheWriterEachUpdatedRow_withTheOneItReplaces() {
            final Map<Integer, Integer> replacedBy = new HashMap<>();
            final AggregatePart<String, Integer> updated = new AggregatePart<>(
                    "rows",
                    Map.of("a", 1, "b", 2, "c", 3),
                    () -> Map.of("a", 10, "b", 2, "c", 30, "d", 40),
                    new NoWrites<>() {
                        @Override
                        public List<Integer> update(List<Integer> rows, List<Integer> replaced) {
                            for (int i = 0; i < rows.size(); i++) {
                                replacedBy.put(replaced.get(i), rows.get(i));
                            }
                            return rows;
                        }
                    },
                    held -> Map.of());

            updated.upsert(updated.changes());

            assertThat(replacedBy).isEqualTo(Map.of(1, 10, 3, 30));
        }
    }

    @Nested
    class Committed {
        @Test
        void committed_shouldMakeNextDiffEmpty() {
            memory.put("a", 5);
            memory.put("c", 3);
            memory.remove("b");

            part.committed(part.changes());

            assertThat(part.changes().isEmpty()).isTrue();
        }
    }

    /** An ordinary save of a part taken as values: the writer compares while the loop goes on. */
    @Nested
    class Diff {
        private Map<String, Integer> values = Map.of("a", 5, "b", 2);
        private int built;
        private final AggregatePart<String, Integer> taken = new AggregatePart<>(
                "test_rows",
                Map.of("a", 1, "b", 2),
                () -> new Snapshot<>() {
                    private final Map<String, Integer> now = values;

                    @Override
                    public Set<String> keys() {
                        return now.keySet();
                    }

                    @Override
                    public Map<String, Integer> rows(Function<String, Integer> saved) {
                        built++;
                        return now;
                    }
                },
                new NoWrites<>(),
                held -> Map.of(),
                null,
                () -> null);

        @Test
        void diff_shouldBuildNoRow_andNotKnowYetWhetherThereIsSomethingToWrite() {
            values = Map.of("a", 1, "b", 2);

            final PartDiff<String, Integer> actual = taken.diff();

            assertThat(built).isZero();
            assertThat(actual.isKnownToBeEmpty()).isFalse();
            assertThat(actual.changes().isEmpty()).isTrue();
        }

        @Test
        void diff_shouldBeOfTheMoment_whenARowIsCommittedElsewhereMeanwhile() {
            final PartDiff<String, Integer> actual = taken.diff();

            taken.committedElsewhere(Map.of("c", 3), List.of("b"));

            assertThat(actual.changes()).isEqualTo(RowChanges.of(Map.of("a", 1, "b", 2), Map.of("a", 5, "b", 2)));
        }

        @Test
        void committed_shouldKeepWhatWasCommittedElsewhereMeanwhile() {
            final PartDiff<String, Integer> diff = taken.diff();
            taken.committedElsewhere(Map.of("c", 3), List.of("b"));

            taken.committed(diff.changes());

            values = Map.of("a", 5, "c", 3);
            assertThat(taken.changes().isEmpty()).isTrue();
        }
    }

    /** The loop only picks up references: how long it takes does not depend on how many rows there are. */
    @Nested
    class Freeze {
        private int built;
        private final AggregatePart<String, Integer> taken = new AggregatePart<>(
                "test_rows",
                Map.of("a", 1, "b", 2),
                () -> new Snapshot<>() {
                    @Override
                    public Set<String> keys() {
                        return Set.of("a", "c");
                    }

                    @Override
                    public Map<String, Integer> rows(Function<String, Integer> saved) {
                        built++;
                        return Map.of("a", 5, "c", 3);
                    }
                },
                new NoWrites<>(),
                held -> Map.of("a", 1, "b", 2),
                null,
                () -> null);

        @Test
        void freeze_shouldBuildNoRow() {
            taken.freeze();

            assertThat(built).isZero();
        }

        @Test
        void reconciled_shouldTakeTheRowsTheWriterHasSettled() {
            final AggregatePart.Frozen<String, Integer> frozen = taken.freeze();
            final RowChanges<String, Integer> written = taken.changesAgainstDatabase(frozen);
            frozen.settle(written);

            taken.reconciled(frozen, written);

            assertThat(built).isOne();
            assertThat(taken.changes().isEmpty()).isTrue();
        }
    }

    @Nested
    class CommittedElsewhere {
        @Test
        void committedElsewhere_shouldNotDeleteRemovedKey() {
            memory.remove("b");

            part.committedElsewhere(Map.of(), Set.of("b"));

            assertThat(part.changes().isEmpty()).isTrue();
        }

        @Test
        void committedElsewhere_shouldNotRewriteWrittenRow() {
            memory.put("c", 3);

            part.committedElsewhere(Map.of("c", 3), List.of());

            assertThat(part.changes().isEmpty()).isTrue();
        }
    }

    @Nested
    class DeletedElsewhere {
        @Test
        void deletedElsewhere_shouldInsertTheRowOfMemory_thatTookThePlaceOfAGoneOne() {
            memory.put("b", 5);

            part.deletedElsewhere(row -> row == 2);

            assertThat(part.changes().inserts()).containsExactly(Map.entry("b", 5));
            assertThat(part.changes().updates()).isEmpty();
        }

        @Test
        void deletedElsewhere_shouldLeaveTheOtherRows() {
            part.deletedElsewhere(row -> row == 7);

            assertThat(part.changes().isEmpty()).isTrue();
        }
    }

    @Nested
    class Movable {
        private final Set<String> destroyed = new HashSet<>();
        private final Map<String, Row> moving = new HashMap<>(Map.of("a", new Row(1, 1), "b", new Row(2, 1)));
        private final List<Map<String, Row>> stored = new ArrayList<>();
        private final List<Set<String>> deleted = new ArrayList<>();
        private final List<Set<String>> readFor = new ArrayList<>();
        private final Map<String, Row> storedRows = new HashMap<>();
        private Map<String, Row> database = Map.of();
        private final AggregatePart<String, Row> movable = new AggregatePart<>(
                "items",
                Map.of("a", new Row(1, 1), "b", new Row(2, 1)),
                () -> Snapshot.of(Map.copyOf(moving)),
                new VersionWriter(),
                held -> {
                    readFor.add(held);
                    return database;
                },
                new MovableRows<String, Row>() {
                    @Override
                    public Set<String> destroyed() {
                        return destroyed;
                    }

                    @Override
                    public boolean isGone(Row memory) {
                        throw new AssertionError("Only a refused row asks for less");
                    }

                    @Override
                    public List<Row> bases(Row memory, Row stored) {
                        return List.of(memory);
                    }

                    @Override
                    public Row rebase(Row memory, Row stored) {
                        return new Row(memory.value(), stored == null ? 0 : stored.version());
                    }

                    @Override
                    public void committed(Map<String, Row> rows, Set<String> keys) {
                        stored.add(rows);
                        deleted.add(keys);
                    }

                    @Override
                    public Row storedRow(String key) {
                        return storedRows.get(key);
                    }
                },
                () -> null);

        private record Row(int value, long version) {}

        private static final class VersionWriter implements PartWriter<Row> {
            @Override
            public List<Row> insert(List<Row> rows) {
                return update(rows);
            }

            @Override
            public List<Row> update(List<Row> rows) {
                return rows.stream()
                        .map(row -> new Row(row.value(), row.version() + 1))
                        .toList();
            }

            @Override
            public void delete(Collection<Row> rows) {}
        }

        @Test
        void changes_shouldRelease_whenTheKeyLeftWithoutItsEntityDestroyed() {
            moving.remove("b");

            final RowChanges<String, Row> actual = movable.changes();

            assertThat(actual.deletes()).isEmpty();
            assertThat(actual.releases()).containsExactly("b");
        }

        @Test
        void changes_shouldDelete_whenTheEntityOfTheLeftKeyWasDestroyed() {
            destroyed.add("b");
            moving.remove("b");

            final RowChanges<String, Row> actual = movable.changes();

            assertThat(actual.deletes()).isEqualTo(Map.of("b", new Row(2, 1)));
            assertThat(actual.releases()).isEmpty();
        }

        @Test
        void changes_shouldForgetTheDestroyedMark_whenTheKeyIsInMemoryAgain() {
            destroyed.add("a");

            movable.changes();

            assertThat(destroyed).isEmpty();
        }

        @Test
        void changes_shouldDeleteTheStoredRow_whenAnEntityThatArrivedSinceTheLastCommitWasDestroyed() {
            destroyed.add("c");
            storedRows.put("c", new Row(3, 4));

            final RowChanges<String, Row> actual = movable.changes();

            assertThat(actual.deletes()).isEqualTo(Map.of("c", new Row(3, 4)));
        }

        @Test
        void committed_shouldDropTheReleasedKeyFromTheSavedRows() {
            moving.remove("b");
            movable.committed(movable.changes());
            moving.put("b", new Row(2, 1));

            final RowChanges<String, Row> actual = movable.changes();

            assertThat(actual.inserts()).isEqualTo(Map.of("b", new Row(2, 1)));
        }

        @Test
        void committed_shouldForgetDestroyedKeys_thatHaveNoSavedRow() {
            destroyed.add("never-saved");

            movable.committed(movable.changes());

            assertThat(destroyed).isEmpty();
        }

        @Test
        void committed_shouldKeepTheDestroyedMark_whenTheEntityWasDestroyedAfterTheDiff() {
            final RowChanges<String, Row> diffed = movable.changes();
            destroyed.add("c");
            storedRows.put("c", new Row(3, 4));

            movable.committed(diffed);

            assertThat(destroyed).containsExactly("c");
        }

        @Test
        void committed_shouldForgetTheDestroyedMark_whenTheDeleteOfItsStoredRowCommitted() {
            destroyed.add("c");
            storedRows.put("c", new Row(3, 4));

            movable.committed(movable.changes());

            assertThat(destroyed).isEmpty();
        }

        @Test
        void committed_shouldHandTheRowsAsWrittenAndTheDeletedKeysToTheHook() {
            destroyed.add("b");
            moving.remove("b");
            moving.put("c", new Row(3, 0));

            movable.committed(movable.upsert(movable.changes()));
            moving.put("c", new Row(3, 1));

            assertThat(stored).containsExactly(Map.of("c", new Row(3, 1)));
            assertThat(deleted).containsExactly(Set.of("b"));
            assertThat(movable.changes().isEmpty()).isTrue();
        }

        @Test
        void reconciled_shouldForgetTheDestroyedMark_whenALostCommitHasDeletedTheRow() {
            destroyed.add("b");
            storedRows.put("b", new Row(2, 1));
            moving.remove("b");
            database = Map.of("a", new Row(1, 1));

            reconcile();

            assertThat(destroyed).isEmpty();
            assertThat(movable.changes().isEmpty()).isTrue();
        }

        @Test
        void reconciled_shouldKeepTheDestroyedMark_whenTheEntityWasDestroyedDuringTheSave() {
            database = Map.of("a", new Row(1, 1), "b", new Row(2, 1));
            final AggregatePart.Frozen<String, Row> frozen = movable.freeze();
            final RowChanges<String, Row> written = movable.changesAgainstDatabase(frozen);
            destroyed.add("b");
            moving.remove("b");

            movable.reconciled(frozen, written);

            assertThat(movable.changes().deletes()).isEqualTo(Map.of("b", new Row(2, 1)));
        }

        @Test
        void reconciled_shouldKeepTheDestroyedMark_whenTheDatabaseRefusedSomething() {
            destroyed.add("b");
            storedRows.put("b", new Row(2, 1));
            moving.remove("b");
            final AggregatePart.Frozen<String, Row> frozen = movable.freeze();

            movable.reconciled(
                    frozen,
                    movable.changesAgainstDatabase(frozen).toBuilder()
                            .refused(true)
                            .build());

            assertThat(destroyed).containsExactly("b");
        }

        private void reconcile() {
            final AggregatePart.Frozen<String, Row> frozen = movable.freeze();
            movable.reconciled(frozen, movable.changesAgainstDatabase(frozen));
        }

        @Test
        void changesAgainstDatabase_shouldReadWithTheKeysMemoryHolds() {
            movable.changesAgainstDatabase(movable.freeze());

            assertThat(readFor).containsExactly(Set.of("a", "b"));
        }

        @Test
        void changesAgainstDatabase_shouldReadTheKeysOfDestroyedEntities() {
            destroyed.add("c");

            movable.changesAgainstDatabase(movable.freeze());

            assertThat(readFor).containsExactly(Set.of("a", "b", "c"));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("reconciliations")
        void changesAgainstDatabase_shouldLetMemoryWin_overTheStoredRows(
                Map<String, Row> inDatabase,
                Map<String, Row> inMemory,
                Set<String> destroyedKeys,
                RowChanges<String, Row> expected) {
            database = inDatabase;
            moving.clear();
            moving.putAll(inMemory);
            destroyed.addAll(destroyedKeys);

            final RowChanges<String, Row> actual = movable.changesAgainstDatabase(movable.freeze());

            assertThat(actual.toBuilder().replaced(Map.of()).build()).isEqualTo(expected);
            assertThat(actual.replaced())
                    .as("what the database has in the place of each update")
                    .isEqualTo(inDatabase.entrySet().stream()
                            .filter(row -> expected.updates().containsKey(row.getKey()))
                            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        }

        static Stream<Arguments> reconciliations() {
            return Stream.of(
                    Arguments.of(
                            Named.of("equal rows are left alone", Map.of("a", new Row(1, 1))),
                            Map.of("a", new Row(1, 1)),
                            Set.of(),
                            changes(Map.of(), Map.of(), Map.of(), Set.of())),
                    Arguments.of(
                            Named.of(
                                    "a row equal but for its version takes the stored one", Map.of("a", new Row(1, 5))),
                            Map.of("a", new Row(1, 4)),
                            Set.of(),
                            changes(Map.of(), Map.of("a", new Row(1, 5)), Map.of(), Set.of())),
                    Arguments.of(
                            Named.of("a changed row is written under the stored version", Map.of("a", new Row(1, 5))),
                            Map.of("a", new Row(9, 4)),
                            Set.of(),
                            changes(Map.of(), Map.of("a", new Row(9, 5)), Map.of(), Set.of())),
                    Arguments.of(
                            Named.of("a row the database lacks is inserted as new", Map.<String, Row>of()),
                            Map.of("a", new Row(1, 4)),
                            Set.of(),
                            changes(Map.of("a", new Row(1, 0)), Map.of(), Map.of(), Set.of())),
                    Arguments.of(
                            Named.of(
                                    "a stored row memory does not hold is released",
                                    Map.of("a", new Row(1, 1), "b", new Row(2, 3))),
                            Map.of("a", new Row(1, 1)),
                            Set.of(),
                            changes(Map.of(), Map.of(), Map.of(), Set.of("b"))),
                    Arguments.of(
                            Named.of(
                                    "a stored row of a destroyed entity is deleted",
                                    Map.of("a", new Row(1, 1), "b", new Row(2, 3))),
                            Map.of("a", new Row(1, 1)),
                            Set.of("b"),
                            changes(Map.of(), Map.of(), Map.of("b", new Row(2, 3)), Set.of())));
        }

        private static RowChanges<String, Row> changes(
                Map<String, Row> inserts, Map<String, Row> updates, Map<String, Row> deletes, Set<String> releases) {
            return RowChanges.<String, Row>builder()
                    .inserts(inserts)
                    .updates(updates)
                    .replaced(Map.of())
                    .deletes(deletes)
                    .releases(releases)
                    .unstored(Set.of())
                    .build();
        }
    }
}
