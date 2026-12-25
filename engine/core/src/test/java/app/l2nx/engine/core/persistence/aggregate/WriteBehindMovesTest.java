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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tuple;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Money moves between accounts while the saves of earlier moves run, fail, or commit without an answer: a crash after any
 * commit must find all of it, so no commit may hold one end of a move without the other.
 */
class WriteBehindMovesTest {
    private static final int START = 1_000;

    @Group
    class Link {
        @Property(tries = 4_000)
        void link_shouldKeepTheSumOfTheDatabase_afterEveryCommit(
                @ForAll("steps") List<Step> steps, @ForAll boolean oneMemberAtATime) {
            final Bank bank = new Bank(oneMemberAtATime ? Duration.ZERO : Duration.ofDays(1));

            steps.forEach(step -> step.work().accept(bank));
            bank.settle();

            assertThat(bank.torn).isEmpty();
            if (bank.dead) {
                return;
            }
            assertThat(bank.stored).isEqualTo(bank.memory);
            assertThat(bank.stopped).isEqualTo(bank.stopping);
            assertThat(bank.leaving).as("still waiting for their last save").isEmpty();
            assertThat(bank.inFlight.aggregates()).isEmpty();
            assertThat(bank.writeBehind.unsavedAge()).isZero();
        }

        @Example
        void stop_shouldEnd_whenAGroupWithNothingToWriteEndsBeforeItIsWaitedFor() {
            final Bank bank = new Bank(Duration.ZERO);
            bank.move(1, 5, 1);
            bank.move(1, 5, 1);
            bank.mail(0, 2, 1);
            bank.move(3, 1, 2);
            bank.move(5, 3, 2);
            bank.write(0, Answer.COMMITTED);
            bank.write(0, Answer.COMMITTED);
            bank.write(0, Answer.COMMITTED);

            bank.stop();
            bank.settle();

            assertThat(bank.stored).isEqualTo(bank.memory);
            assertThat(bank.stopped).isTrue();
        }

        @Provide
        Arbitrary<List<Step>> steps() {
            final Arbitrary<Integer> accounts = Arbitraries.integers().between(0, Bank.ACCOUNTS - 1);
            final Arbitrary<Step> moves = Combinators.combine(
                            accounts, accounts, Arbitraries.integers().between(1, 9))
                    .as((from, to, sum) ->
                            new Step("move " + sum + " from " + from + " to " + to, bank -> bank.move(from, to, sum)));
            final Arbitrary<Step> writes = Combinators.combine(
                            Arbitraries.integers().between(0, 3), Arbitraries.of(Answer.class))
                    .as((job, answer) -> new Step("write " + job + ": " + answer, bank -> bank.write(job, answer)));
            final Arbitrary<Step> relogs = Arbitraries.integers()
                    .between(0, Bank.CHARACTERS - 1)
                    .map(character -> new Step("relog " + character, bank -> bank.relog(character)));
            final Arbitrary<Step> pauses = Arbitraries.of(0, 20, 20, 100, 1_000, 5_000, 30_000)
                    .map(millis -> new Step("pass " + millis, bank -> bank.pass(millis)));
            final Arbitrary<Integer> characters = Arbitraries.integers().between(0, Bank.CHARACTERS - 1);
            final Arbitrary<Step> values = Combinators.combine(
                            characters, characters, Arbitraries.integers().between(1, 9))
                    .as((from, to, sum) ->
                            new Step("mail " + sum + " from " + from + " to " + to, bank -> bank.mail(from, to, sum)));
            final Arbitrary<Step> levels =
                    characters.map(character -> new Step("level " + character, bank -> bank.level(character)));
            final Arbitrary<Step> stops = Arbitraries.just(new Step("stop the server", Bank::stop));
            return Arbitraries.frequencyOf(
                            Tuple.of(24, moves),
                            Tuple.of(20, writes),
                            Tuple.of(4, relogs),
                            Tuple.of(8, pauses),
                            Tuple.of(4, values),
                            Tuple.of(4, levels),
                            Tuple.of(1, stops),
                            Tuple.of(1, Arbitraries.just(new Step("the loop dies", Bank::die))))
                    .list()
                    .ofMaxSize(60);
        }
    }

    private record Step(String name, Consumer<Bank> work) {
        @Override
        public String toString() {
            return name;
        }
    }

    private enum Answer {
        COMMITTED,
        FAILED,
        /** The commit went through, but the server is told that it failed. */
        LOST
    }

    /** The first accounts are characters, which save themselves; the rest are rows nobody holds, as a clan warehouse. */
    private static final class Bank implements PlatformTransactionManager {
        private static final int CHARACTERS = 6;
        private static final int ACCOUNTS = 8;

        private final ManualGameClock clock =
                new ManualGameClock(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
        private final Loop loop = new Loop(
                "test",
                clock,
                42,
                EngineProperties.defaults(),
                new SimpleMeterRegistry(SimpleConfig.DEFAULT, new MockClock()));
        private final List<Runnable> executor = new ArrayList<>();
        private final InFlightAggregates inFlight = new InFlightAggregates();
        private final WriteBehind writeBehind;
        private final Map<UUID, Integer> memory = new TreeMap<>();
        private final Map<UUID, Integer> stored = new TreeMap<>();
        private final Map<UUID, Integer> transaction = new HashMap<>();
        // Their last save runs: they are out of the game, but still in memory.
        private final Collection<UUID> leaving = new TreeSet<>();
        private final Map<UUID, AggregatePart<UUID, Integer>> parts = new HashMap<>();
        private boolean stopping;
        private boolean stopped;
        private boolean dead;
        // What a crash would show; collected, for the writer takes an exception of a commit for a failed save.
        private final List<String> torn = new ArrayList<>();
        private Answer answer;

        private Bank(Duration linkedShare) {
            writeBehind = new WriteBehind(
                    new AggregateWriter(mock(JdbcTemplate.class), this, executor::add, new SimpleMeterRegistry()),
                    inFlight,
                    loop,
                    Duration.ofSeconds(30),
                    linkedShare,
                    new SimpleMeterRegistry());
            LoopBinding.bindToCurrentThread(loop);
            for (int account = 0; account < ACCOUNTS; account++) {
                memory.put(id(account), START);
                stored.put(id(account), START);
            }
            for (int character = 0; character < CHARACTERS; character++) {
                memory.put(levelOf(id(character)), 1);
                stored.put(levelOf(id(character)), 1);
                register(id(character));
            }
        }

        private static UUID id(int account) {
            return new UUID(account, account * 4_000L);
        }

        private static UUID levelOf(UUID character) {
            return new UUID(character.getMostSignificantBits() + ACCOUNTS, 0);
        }

        private void register(UUID id) {
            writeBehind.register(new Account(id, List.of(part(id), part(levelOf(id)))));
        }

        private AggregatePart<UUID, Integer> part(UUID row) {
            final AggregatePart<UUID, Integer> part = new AggregatePart<>(
                    "accounts",
                    Map.of(row, stored.get(row)),
                    () -> Map.of(row, memory.get(row)),
                    new AccountWriter(row),
                    _ -> Map.of(row, transaction.getOrDefault(row, stored.get(row))));
            parts.put(row, part);
            return part;
        }

        /** Changes a character alone: only its own save writes it. */
        private void level(int character) {
            if (!stopping && !leaving.contains(id(character))) {
                memory.merge(levelOf(id(character)), 1, Integer::sum);
            }
        }

        private void move(int from, int to, int sum) {
            if (stopped || (from == to) || leaving.contains(id(from)) || leaving.contains(id(to))) {
                return;
            }
            memory.merge(id(from), -sum, Integer::sum);
            memory.merge(id(to), sum, Integer::sum);
            final List<UUID> characters = new ArrayList<>();
            final List<UnheldRow> rows = new ArrayList<>();
            for (int account : List.of(from, to)) {
                if (account < CHARACTERS) {
                    characters.add(id(account));
                } else {
                    rows.add(new Row(id(account), this));
                }
            }
            writeBehind.link(characters, rows);
        }

        /** A value transaction: it writes the rows itself, as memory has them when it asks for the hold. */
        private void mail(int from, int to, int sum) {
            if (stopping || (from == to) || leaving.contains(id(from)) || leaving.contains(id(to))) {
                return;
            }
            final Map<UUID, Integer> rows =
                    Map.of(id(from), memory.get(id(from)) - sum, id(to), memory.get(id(to)) + sum);
            writeBehind.hold(
                    rows.keySet(),
                    () -> executor.add(() -> {
                        // An answer that is lost is looked up until it is known.
                        final boolean committed = answer != Answer.FAILED;
                        if (committed) {
                            store(rows);
                        }
                        loop.execute(() -> mailed(rows, committed, id(from), id(to), sum));
                    }),
                    () -> {});
            pass(0);
        }

        private void mailed(Map<UUID, Integer> rows, boolean committed, UUID from, UUID to, int sum) {
            if (committed) {
                memory.merge(from, -sum, Integer::sum);
                memory.merge(to, sum, Integer::sum);
                rows.forEach((id, row) -> parts.get(id).committedElsewhere(Map.of(id, row), List.of()));
            }
            writeBehind.end(rows.keySet());
        }

        /** Everybody leaves memory at once, whatever still waits to be saved. */
        private void die() {
            if (dead) {
                return;
            }
            stopping = true;
            stopped = true;
            dead = true;
            writeBehind.startLastSaves();
            IntStream.range(0, CHARACTERS).mapToObj(Bank::id).forEach(writeBehind::unregister);
        }

        private void stop() {
            if (stopping) {
                return;
            }
            stopping = true;
            writeBehind.saveAll(() -> {
                if (dead) {
                    return;
                }
                stopped = true;
                if (!stored.equals(memory)) {
                    torn.add("the server stopped with " + stored + " in the database and " + memory + " in memory");
                }
            });
            pass(0);
        }

        private void write(int job, Answer answered) {
            if (executor.isEmpty()) {
                return;
            }
            answer = answered;
            executor.remove(job % executor.size()).run();
            pass(0);
        }

        /** Leaves with a last save, repeated until it commits, and comes back. */
        private void relog(int character) {
            if (leaving.add(id(character))) {
                saveLast(id(character));
            }
        }

        private void saveLast(UUID id) {
            if (dead) {
                return;
            }
            writeBehind.save(id, CommitMode.SYNCHRONOUS, outcome -> {
                if (!(outcome instanceof SaveOutcome.Committed)) {
                    loop.schedule(() -> saveLast(id), 1_000, TimeUnit.MILLISECONDS);
                    return;
                }
                if (dead) {
                    return;
                }
                writeBehind.unregister(id);
                for (UUID row : List.of(id, levelOf(id))) {
                    if (!memory.get(row).equals(stored.get(row))) {
                        torn.add(row + " left with " + memory.get(row) + " and the database has " + stored.get(row));
                    }
                }
                register(id);
                leaving.remove(id);
            });
        }

        private void pass(int millis) {
            clock.advance(Duration.ofMillis(millis));
            loop.runPass(clock.gameMillis());
        }

        /** The database answers again, long enough for the last pause and window. */
        private void settle() {
            for (int second = 0; second < 60; second++) {
                while (!executor.isEmpty()) {
                    write(0, Answer.COMMITTED);
                }
                pass(1_000);
            }
        }

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            transaction.clear();
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            if (answer != Answer.FAILED) {
                store(transaction);
            }
            if (answer != Answer.COMMITTED) {
                throw new TransactionSystemException("no answer to the commit");
            }
        }

        private void store(Map<UUID, Integer> rows) {
            stored.putAll(rows);
            final int sum = IntStream.range(0, ACCOUNTS)
                    .map(account -> stored.get(id(account)))
                    .sum();
            if (sum != ACCOUNTS * START) {
                torn.add(sum + " in the database after a commit of " + rows.keySet());
            }
        }

        @Override
        public void rollback(TransactionStatus status) {
            transaction.clear();
        }

        private record Account(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
            @Override
            public String type() {
                return "account";
            }
        }

        private record Row(UUID id, Bank bank) implements UnheldRow {
            @Override
            public Write freeze(boolean reconcile) {
                final int sum = bank.memory.get(id);
                return () -> {
                    bank.transaction.put(id, sum);
                    return () -> {};
                };
            }

            @Override
            public boolean equals(Object other) {
                return (other instanceof Row row) && row.id.equals(id);
            }

            @Override
            public int hashCode() {
                return id.hashCode();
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
                transaction.put(id, rows.getFirst());
                return rows;
            }

            @Override
            public void delete(Collection<Integer> rows) {
                throw new IllegalStateException("an account is never deleted");
            }
        }
    }
}
