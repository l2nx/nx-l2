/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;

/** Whatever is done for a member takes a millisecond here, so a pass has time for {@link #A_PASS} of them. */
class WriteBehindPortionsTest {
    private static final int A_PASS = 5;
    private static final int PORTION_MILLIS = 20;
    // The lower half puts the end of everybody's window hours away.
    private static final long NO_WINDOW = Duration.ofHours(12).toMillis();
    private static final UUID CASTLE = id(0);

    private final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
    private final Loop loop = new Loop(
            "test",
            clock,
            42,
            EngineProperties.defaults(),
            new SimpleMeterRegistry(SimpleConfig.DEFAULT, new MockClock()));
    private final Queue<Runnable> executor = new ArrayDeque<>();
    private final InFlightAggregates inFlight = new InFlightAggregates();
    private final Database database = new Database();
    private long nanos;
    private final WriteBehind writeBehind = new WriteBehind(
            new AggregateWriter(mock(JdbcTemplate.class), database, executor::add, new SimpleMeterRegistry()),
            inFlight,
            loop,
            Duration.ofDays(1),
            Duration.ofMillis(A_PASS),
            () -> nanos += Duration.ofMillis(1).toNanos(),
            new SimpleMeterRegistry());

    private final Map<UUID, Integer> memory = new HashMap<>();
    private final List<UUID> taken = new ArrayList<>();

    @BeforeEach
    void bindLoop() {
        LoopBinding.bindToCurrentThread(loop);
    }

    @Nested
    class Link {
        @Test
        void link_shouldTakeABigGroupOverPasses_andWriteItInOneCommit() {
            final List<UUID> group = register(23);
            pay(group);

            pass(0);

            assertThat(taken).hasSize(A_PASS);
            assertThat(executor).isEmpty();
            for (int portion = 0; portion < 4; portion++) {
                final int before = taken.size();
                pass(PORTION_MILLIS);
                assertThat(taken.size() - before).isLessThanOrEqualTo(A_PASS);
            }
            assertThat(taken).containsExactlyElementsOf(group);
            write();
            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldTakeASmallGroupInThePassThatLinkedIt() {
            final List<UUID> group = register(A_PASS);
            pay(group);

            pass(0);

            assertThat(executor).hasSize(1);
        }

        @Test
        void link_shouldTakeBothEndsOfAMoveAgain_whenItTouchesAMemberThatIsTaken() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);
            final UUID first = group.getFirst();
            final UUID last = group.getLast();

            move(last, first, 3);
            pass(PORTION_MILLIS);
            pass(PORTION_MILLIS);
            write();

            assertThat(taken).hasSize(13).endsWith(last).containsOnlyOnceElementsOf(group.subList(1, 11));
            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldTakeNoMoreThanItsShare_whenAMoveAsksForTheGroupOnceMoreInThatInterval() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);

            move(group.getFirst(), group.getLast(), 3);
            pass(0);

            assertThat(taken).hasSize(A_PASS);
        }

        @Test
        void link_shouldBringANewHolderIntoTheGroup_whenItMovesWithAMemberThatIsTaken() {
            final List<UUID> group = register(12);
            final UUID stranger = id(77);
            register(stranger);
            pay(group);
            pass(0);

            move(group.getFirst(), stranger, 3);
            pass(PORTION_MILLIS);
            pass(PORTION_MILLIS);
            write();

            assertThat(database.commits).containsExactly(memory);
        }

        /** The castle takes its tax from each of them, and is in every one of these moves. */
        @Test
        void link_shouldWriteTheGroup_whenSomebodyNewBuysInEveryPass() {
            register(CASTLE);
            final List<UUID> group = register(200);
            pay(group);
            move(group.getFirst(), CASTLE, 1);

            int passes = 0;
            while (executor.isEmpty()) {
                final UUID buyer = id(1_000 + passes);
                register(buyer);
                pass(PORTION_MILLIS);
                if (executor.isEmpty()) {
                    move(buyer, CASTLE, 1);
                }
                passes++;
                assertThat(passes).as("passes until all are taken").isLessThan(100);
            }

            // 40 for the 200, then three more of the buyers in each: the castle is taken again and one comes in.
            assertThat(passes).isBetween(50, 60);
            write();
            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldTakeTheRestAtOnce_whenItsMembersMoveFasterThanTheyAreTaken() {
            final List<UUID> group = register(20);
            pay(group);
            int passes = 0;
            while (executor.isEmpty()) {
                pass(PORTION_MILLIS);
                if (executor.isEmpty()) {
                    pay(group);
                }
                passes++;
                assertThat(passes).as("passes until all are taken").isLessThan(100);
            }

            assertThat(taken)
                    .as("four times each, the portion that found it out, and all at once")
                    .hasSizeBetween(100, 110);
            write();
            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldWaitForAHolderThatIsBeingWritten_whenItJoinsWhileTheGroupIsTaken() {
            final List<UUID> group = register(12);
            final UUID stranger = id(77);
            register(stranger);
            pay(group);
            pass(0);
            inFlight.tryBegin(stranger);

            move(group.getFirst(), stranger, 3);
            passes(10);
            assertThat(executor).isEmpty();
            inFlight.end(stranger);
            passes(10);
            write();

            assertThat(database.commits).containsExactly(memory);
            assertThat(inFlight.aggregates()).isEmpty();
        }

        @Test
        void link_shouldLeaveToTheNextSave_whatAMemberDoesAloneAfterItIsTaken() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);
            final UUID first = group.getFirst();
            final Map<UUID, Integer> whenTaken = new HashMap<>(memory);

            memory.merge(first, 100, Integer::sum);
            passes(3);
            write();

            assertThat(database.commits).containsExactly(whenTaken);
            assertThat(writeBehind.hasUnsavedChanges(first)).isTrue();
            writeBehind.save(first, CommitMode.PERIODIC, _ -> {});
            write();
            assertThat(database.stored).isEqualTo(memory);
        }

        /** As an item a character lays into a clan warehouse: one holder, and a row that nobody holds. */
        @Test
        void link_shouldWriteBothEnds_whenATakenMemberGivesToARowThatNobodyHolds() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);
            final UUID first = group.getFirst();
            final UUID row = id(99);

            memory.merge(first, -3, Integer::sum);
            memory.put(row, 3);
            writeBehind.link(List.of(first), List.of(new Row(row)));
            passes(3);
            write();

            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldTakeAMemberAgain_whenItCameBackIntoMemoryMeanwhile() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);
            final UUID first = group.getFirst();

            register(first);
            memory.merge(first, 7, Integer::sum);
            passes(3);
            write();

            assertThat(database.commits).containsExactly(memory);
        }

        @Test
        void link_shouldCompareAllWithTheDatabase_whenAFailedGroupJoinsAfterSomeAreTaken() {
            final List<UUID> failed = register(2);
            pay(failed);
            pass(0);
            database.answers = false;
            write();
            database.answers = true;
            final List<UUID> group = registerFrom(100, 12);
            pay(group);
            pass(PORTION_MILLIS);

            move(group.getFirst(), failed.getFirst(), 5);
            passes(200);
            write();

            assertThat(database.stored).isEqualTo(memory);
            assertThat(inFlight.aggregates()).isEmpty();
        }

        /** More than one read takes: each member has to get its own changes back. */
        @Test
        void link_shouldSaveEachMember_whenABigGroupIsComparedWithTheDatabase() {
            pay(register(450));
            passes(90);
            database.answers = false;
            write();
            database.answers = true;

            passes(200);
            write();

            assertThat(database.commits).containsExactly(memory);
            passes(90);
            assertThat(inFlight.aggregates()).isEmpty();
            assertThat(memory.keySet()).noneMatch(writeBehind::hasUnsavedChanges);
        }

        @Test
        void link_shouldHandTheCommitBackInPortions_andLetGoOfAllAtTheEnd() {
            final List<UUID> group = register(12);
            pay(group);
            passes(3);

            executor.remove().run();
            pass(PORTION_MILLIS);

            assertThat(group.stream().filter(writeBehind::hasUnsavedChanges)).hasSize(12 - A_PASS);
            assertThat(inFlight.aggregates()).hasSize(12);
            passes(2);
            assertThat(group).noneMatch(writeBehind::hasUnsavedChanges);
            assertThat(inFlight.aggregates()).isEmpty();
        }
    }

    @Nested
    class Hold {
        @Test
        void hold_shouldRefuse_whenOneOfThemIsTaken() {
            final List<UUID> group = register(12);
            pay(group);
            pass(0);
            final List<String> answers = new ArrayList<>();

            writeBehind.hold(Set.of(group.getFirst()), () -> answers.add("held"), () -> answers.add("refused"));

            assertThat(answers).containsExactly("refused");
        }
    }

    @Nested
    class LastSaves {
        @Test
        void saveAll_shouldTakeTheRestOfTheGroupAtOnce() {
            pay(register(100));
            pass(0);

            writeBehind.saveAll(() -> {});

            assertThat(executor).hasSize(1);
            write();
            assertThat(database.stored).isEqualTo(memory);
        }

        @Test
        void startLastSaves_shouldTakeTheRestOfTheGroupAtOnce() {
            pay(register(100));
            pass(0);

            writeBehind.startLastSaves();

            executor.remove().run();
            assertThat(database.commits).containsExactly(memory);
        }

        /** Its timer never comes any more: the members without the commit would stay in flight and not be saved again. */
        @Test
        void startLastSaves_shouldSaveWhatEachDidSince_whenACommitIsStillBeingHandedBack() {
            final List<UUID> group = register(12);
            pay(group);
            passes(3);
            executor.remove().run();
            pass(PORTION_MILLIS);
            group.forEach(member -> memory.merge(member, 100, Integer::sum));

            writeBehind.startLastSaves();

            assertThat(inFlight.aggregates()).as("saved once more").hasSize(12);
            while (!executor.isEmpty()) {
                executor.remove().run();
            }
            assertThat(database.stored).isEqualTo(memory);
        }

        @Test
        void startLastSaves_shouldTakeAGroupLinkedInTheSameTaskAtOnce() {
            pay(register(100));

            writeBehind.startLastSaves();

            executor.remove().run();
            assertThat(database.commits).containsExactly(memory);
        }
    }

    private static UUID id(int holder) {
        return new UUID(holder, NO_WINDOW);
    }

    private List<UUID> register(int members) {
        return registerFrom(1, members);
    }

    private List<UUID> registerFrom(int first, int members) {
        final List<UUID> ids = IntStream.range(first, first + members)
                .mapToObj(WriteBehindPortionsTest::id)
                .toList();
        ids.forEach(this::register);
        return ids;
    }

    private void register(UUID id) {
        memory.putIfAbsent(id, 1_000);
        database.stored.putIfAbsent(id, 1_000);
        writeBehind.register(new Account(
                id,
                List.of(new AggregatePart<>(
                        "accounts",
                        Map.of(id, database.stored.get(id)),
                        () -> {
                            taken.add(id);
                            return Map.of(id, memory.get(id));
                        },
                        new AccountWriter(id),
                        _ -> Map.of(id, database.stored.get(id))))));
    }

    /** One move of them all: each gives to the next one more than it gets. */
    private void pay(List<UUID> group) {
        for (int i = 0; i < group.size(); i++) {
            memory.merge(group.get(i), -(i + 1), Integer::sum);
            memory.merge(group.get((i + 1) % group.size()), i + 1, Integer::sum);
        }
        writeBehind.link(group, List.of());
    }

    private void move(UUID from, UUID to, int sum) {
        memory.merge(from, -sum, Integer::sum);
        memory.merge(to, sum, Integer::sum);
        writeBehind.link(List.of(from, to), List.of());
    }

    private void pass(int millis) {
        clock.advance(Duration.ofMillis(millis));
        loop.runPass(clock.gameMillis());
    }

    private void passes(int portions) {
        for (int i = 0; i < portions; i++) {
            pass(PORTION_MILLIS);
        }
    }

    /** Whatever the executor has, and its answer. */
    private void write() {
        while (!executor.isEmpty()) {
            executor.remove().run();
        }
        passes(3);
    }

    private record Account(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "account";
        }
    }

    private final class Row implements UnheldRow {
        private final UUID id;

        private Row(UUID id) {
            this.id = id;
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public Write freeze(boolean reconcile) {
            final int sum = memory.get(id);
            return () -> {
                database.transaction.put(id, sum);
                return () -> {};
            };
        }
    }

    private final class AccountWriter implements PartWriter<Integer> {
        private final UUID id;

        private AccountWriter(UUID id) {
            this.id = id;
        }

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            database.transaction.put(id, rows.getFirst());
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {
            throw new IllegalStateException("an account is never deleted");
        }
    }

    private static final class Database implements PlatformTransactionManager {
        private final Map<UUID, Integer> stored = new HashMap<>();
        private final Map<UUID, Integer> transaction = new HashMap<>();
        /** All that is stored, after each commit. */
        private final List<Map<UUID, Integer>> commits = new ArrayList<>();

        private boolean answers = true;

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            transaction.clear();
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            if (!answers) {
                throw new TransactionSystemException("no database");
            }
            stored.putAll(transaction);
            commits.add(new HashMap<>(stored));
        }

        @Override
        public void rollback(TransactionStatus status) {
            transaction.clear();
        }
    }
}
