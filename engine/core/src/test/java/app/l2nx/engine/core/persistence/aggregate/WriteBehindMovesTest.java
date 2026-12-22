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
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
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
        @Property(tries = 2_000)
        void link_shouldKeepTheSumOfTheDatabase_afterEveryCommit(@ForAll("steps") List<Step> steps) {
            final Bank bank = new Bank();

            steps.forEach(step -> step.work().accept(bank));
            bank.settle();

            assertThat(bank.torn).isEmpty();
            assertThat(bank.stored).isEqualTo(bank.memory);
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
            final Arbitrary<Step> pauses = Arbitraries.of(100, 1_000, 5_000, 30_000)
                    .map(millis -> new Step("pass " + millis, bank -> bank.pass(millis)));
            return Arbitraries.frequencyOf(
                            Tuple.of(6, moves), Tuple.of(4, writes), Tuple.of(1, relogs), Tuple.of(2, pauses))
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
        private final WriteBehind writeBehind = new WriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), this, executor::add, new SimpleMeterRegistry()),
                new InFlightAggregates(),
                loop,
                Duration.ofSeconds(30),
                new SimpleMeterRegistry());
        private final Map<UUID, Integer> memory = new TreeMap<>();
        private final Map<UUID, Integer> stored = new TreeMap<>();
        private final Map<UUID, Integer> transaction = new HashMap<>();
        // Their last save runs: they are out of the game, but still in memory.
        private final Collection<UUID> leaving = new TreeSet<>();
        // What a crash would show; collected, for the writer takes an exception of a commit for a failed save.
        private final List<String> torn = new ArrayList<>();
        private Answer answer;

        private Bank() {
            LoopBinding.bindToCurrentThread(loop);
            for (int account = 0; account < ACCOUNTS; account++) {
                memory.put(id(account), START);
                stored.put(id(account), START);
            }
            for (int character = 0; character < CHARACTERS; character++) {
                register(id(character));
            }
        }

        private static UUID id(int account) {
            return new UUID(account, account * 4_000L);
        }

        private void register(UUID id) {
            writeBehind.register(new Account(
                    id,
                    List.of(new AggregatePart<>(
                            "accounts",
                            Map.of(id, stored.get(id)),
                            () -> Map.of(id, memory.get(id)),
                            new AccountWriter(id),
                            _ -> Map.of(id, transaction.getOrDefault(id, stored.get(id)))))));
        }

        private void move(int from, int to, int sum) {
            if ((from == to) || leaving.contains(id(from)) || leaving.contains(id(to))) {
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
            writeBehind.save(id, CommitMode.SYNCHRONOUS, outcome -> {
                if (!(outcome instanceof SaveOutcome.Committed)) {
                    loop.schedule(() -> saveLast(id), 1_000, TimeUnit.MILLISECONDS);
                    return;
                }
                writeBehind.unregister(id);
                if (!memory.get(id).equals(stored.get(id))) {
                    torn.add(id + " left with " + memory.get(id) + " and the database has " + stored.get(id));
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
                stored.putAll(transaction);
                final int sum =
                        stored.values().stream().mapToInt(Integer::intValue).sum();
                if (sum != ACCOUNTS * START) {
                    torn.add(sum + " in the database after a commit of " + transaction.keySet());
                }
            }
            if (answer != Answer.COMMITTED) {
                throw new TransactionSystemException("no answer to the commit");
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
