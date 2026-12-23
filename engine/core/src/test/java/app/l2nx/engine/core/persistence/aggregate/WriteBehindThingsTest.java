/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tuple;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Things come up, change hands, are used up, sold and bought back while saves run, fail, or commit without an answer: in
 * the end the database has what memory has, and no save fails any more.
 */
class WriteBehindThingsTest {
    /** A multiple of every number of possible steps up to ten: none is chosen more often than another. */
    private static final int CHOICES = 2_520;

    @Property(tries = 10_000)
    void save_shouldLeaveTheThingsOfMemoryInTheDatabase(
            @ForAll("steps") List<Step> steps, @ForAll boolean oneMemberAtATime) {
        final Market market = new Market(oneMemberAtATime);
        steps.forEach(step -> step.work().accept(market));

        market.assertSettles();
    }

    /**
     * Each step is one of those possible at that moment, all of them about one thing: steps chosen freely rarely make a long
     * story of one thing. While a save is being written nothing but its answer and the next pass comes.
     */
    @Property(tries = 40_000)
    void save_shouldLeaveTheThingsOfMemoryInTheDatabase_whateverHappensToOneThing(
            @ForAll @Size(max = 40) List<@IntRange(max = CHOICES - 1) Integer> choices,
            @ForAll boolean oneMemberAtATime) {
        final Market market = new Market(oneMemberAtATime);
        final List<String> done = new ArrayList<>();

        assertThatCode(() -> {
                    choices.forEach(choice -> {
                        final List<Step> possible = market.possible();
                        final Step step = possible.get(choice % possible.size());
                        done.add(step.name());
                        step.work().accept(market);
                    });
                    market.assertSettles();
                })
                .as("steps %s", done)
                .doesNotThrowAnyException();
    }

    @Example
    void save_shouldGoThrough_afterALostCommitHasDeletedAUsedThing() {
        final Market market = new Market(false);
        market.create(0);
        market.settle();
        market.leave(0, false);
        market.pass(30_000);
        market.write(0, Answer.LOST);

        market.assertSettles();
    }

    @Example
    void save_shouldGoThrough_whenAThingIsBoughtBackAfterALostCommitHasDeletedIt() {
        final Market market = new Market(false);
        market.create(0);
        market.settle();
        market.leave(0, true);
        market.pass(30_000);
        market.write(0, Answer.LOST);
        market.settle();
        market.buyBack(0);
        market.failures = 0;

        market.assertSettles();

        assertThat(market.failures)
                .as("saves that failed after it was bought back")
                .isZero();
    }

    @Example
    void save_shouldMatchMemory_whenTheFormerHolderReconciles() {
        final Market market = new Market(false);
        market.create(0);
        market.pass(30_000);
        market.give(0, 1);
        market.leave(0, false);
        market.pass(0);
        market.write(0, Answer.LOST);

        market.assertSettles();
    }

    @Example
    void save_shouldMatchMemory_whenTheNewHolderIsSavedFirst() {
        final Market market = new Market(false);
        market.create(0);
        market.create(1);
        market.pass(30_000);
        market.give(0, 1);
        market.leave(0, false);
        market.write(1, Answer.COMMITTED);
        market.write(0, Answer.COMMITTED);

        market.assertSettles();
    }

    @Example
    void save_shouldMatchMemory_whenAThingComesBackAndLeavesAgainWhileASaveRuns() {
        final Market market = new Market(false);
        market.create(0);
        market.leave(0, true);
        market.buyBack(0);
        market.store(0);
        market.create(0);
        market.pass(0);
        market.take(0, 0);
        market.leave(0, true);

        market.assertSettles();
    }

    @Provide
    Arbitrary<List<Step>> steps() {
        final Arbitrary<Integer> holders = Arbitraries.integers().between(0, Market.HOLDERS - 1);
        final Arbitrary<Integer> things = Arbitraries.integers().between(0, 5);
        final Arbitrary<Step> creations =
                holders.map(holder -> new Step("create for " + holder, market -> market.create(holder)));
        final Arbitrary<Step> gifts = Combinators.combine(things, holders)
                .as((thing, to) -> new Step("give " + thing + " to " + to, market -> market.give(thing, to)));
        final Arbitrary<Step> uses = Combinators.combine(things, Arbitraries.of(true, false))
                .as((thing, sold) -> new Step((sold ? "sell " : "use ") + thing, market -> market.leave(thing, sold)));
        final Arbitrary<Step> returns = things.map(thing -> new Step("buy back " + thing, m -> m.buyBack(thing)));
        final Arbitrary<Step> stores =
                things.map(thing -> new Step("put " + thing + " in the store", market -> market.store(thing)));
        final Arbitrary<Step> takes = Combinators.combine(things, holders)
                .as((thing, by) -> new Step(by + " takes " + thing, market -> market.take(thing, by)));
        final Arbitrary<Step> writes = Combinators.combine(
                        Arbitraries.integers().between(0, 3), Arbitraries.of(Answer.class))
                .as((job, answer) -> new Step("write " + job + ": " + answer, market -> market.write(job, answer)));
        final Arbitrary<Step> pauses = Arbitraries.of(0, 20, 20, 100, 1_000, 5_000, 30_000)
                .map(millis -> new Step("pass " + millis, market -> market.pass(millis)));
        return Arbitraries.frequencyOf(
                        Tuple.of(6, creations),
                        Tuple.of(10, gifts),
                        Tuple.of(8, uses),
                        Tuple.of(4, returns),
                        Tuple.of(6, stores),
                        Tuple.of(6, takes),
                        Tuple.of(16, writes),
                        Tuple.of(10, pauses))
                .list()
                .ofMaxSize(50);
    }

    private record Step(String name, Consumer<Market> work) {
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

    private record Row(String thing, UUID owner, long version) {}

    private static final class Market implements PlatformTransactionManager {
        private static final int HOLDERS = 3;
        private static final UUID STORE = new UUID(9, 9);

        private final ManualGameClock clock =
                new ManualGameClock(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
        private final Loop loop = new Loop(
                "test",
                clock,
                42,
                EngineProperties.defaults(),
                new SimpleMeterRegistry(SimpleConfig.DEFAULT, new MockClock()));
        private final List<Runnable> executor = new ArrayList<>();
        private final WriteBehind writeBehind;

        private final List<Holder> holders = new ArrayList<>();
        private final Map<String, Row> stored = new TreeMap<>();
        private final Map<String, Row> transaction = new HashMap<>();
        /** What each thing believes its row has, 0 for none; one that is used up keeps what it had. */
        private final Map<String, Long> versions = new HashMap<>();
        /** Who sold a thing that still exists. */
        private final Map<String, Holder> sold = new TreeMap<>();

        /** Things nobody holds, as in the warehouse of a clan. */
        private final Set<String> store = new TreeSet<>();

        private int created;
        private int failures;
        private Answer answer = Answer.COMMITTED;

        /** @param oneMemberAtATime how a linked save takes its holders; otherwise all of them in one pass */
        private Market(boolean oneMemberAtATime) {
            writeBehind = new WriteBehind(
                    new AggregateWriter(mock(JdbcTemplate.class), this, executor::add, new SimpleMeterRegistry()),
                    new InFlightAggregates(),
                    loop,
                    Duration.ofSeconds(30),
                    oneMemberAtATime ? Duration.ZERO : Duration.ofDays(1),
                    new SimpleMeterRegistry());
            LoopBinding.bindToCurrentThread(loop);
            for (int i = 0; i < HOLDERS; i++) {
                final Holder holder = new Holder(new UUID(i, i * 4_000L), this);
                holders.add(holder);
                writeBehind.register(holder);
            }
        }

        /** What can happen now to the thing made last. */
        private List<Step> possible() {
            final int thing = created - 1;
            final Holder holder = holderOf(thing);
            final List<Step> possible = new ArrayList<>();
            if (holder != null) {
                final int other = (holders.indexOf(holder) + 1) % HOLDERS;
                possible.add(new Step("sell", market -> market.leave(thing, true)));
                possible.add(new Step("use", market -> market.leave(thing, false)));
                possible.add(new Step("store", market -> market.store(thing)));
                possible.add(new Step("give to " + other, market -> market.give(thing, other)));
            } else if (sold.containsKey("thing " + thing)) {
                possible.add(new Step("buy back", market -> market.buyBack(thing)));
            } else if (store.contains("thing " + thing)) {
                possible.add(new Step("take by 0", market -> market.take(thing, 0)));
                possible.add(new Step("take by 1", market -> market.take(thing, 1)));
            } else {
                possible.add(new Step("create for 0", market -> market.create(0)));
            }
            possible.add(new Step("pass", market -> market.pass(0)));
            possible.add(new Step("pass a portion", market -> market.pass(20)));
            if (executor.isEmpty()) {
                possible.add(new Step("pass a window", market -> market.pass(30_000)));
            } else {
                for (Answer next : Answer.values()) {
                    possible.add(new Step("write: " + next, market -> market.write(0, next)));
                }
            }
            return possible;
        }

        private void create(int holder) {
            final String thing = "thing " + created++;
            versions.put(thing, 0L);
            holders.get(holder).bag.add(thing);
        }

        private void give(int thing, int to) {
            final Holder from = holderOf(thing);
            if (from == null || from == holders.get(to)) {
                return;
            }
            from.bag.remove("thing " + thing);
            holders.get(to).bag.add("thing " + thing);
            writeBehind.link(List.of(from.id, holders.get(to).id), List.of());
        }

        private void store(int thing) {
            final Holder from = holderOf(thing);
            if (from == null) {
                return;
            }
            from.bag.remove("thing " + thing);
            store.add("thing " + thing);
            writeBehind.link(List.of(from.id), List.of(new StoredThing("thing " + thing, this)));
        }

        private void take(int thing, int by) {
            if (!store.remove("thing " + thing)) {
                return;
            }
            holders.get(by).bag.add("thing " + thing);
            final StoredThing row = new StoredThing("thing " + thing, this);
            if (writeBehind.awaitsWrite(row)) {
                writeBehind.link(List.of(holders.get(by).id), List.of(row));
            }
        }

        private void leave(int thing, boolean isSold) {
            final Holder holder = holderOf(thing);
            if (holder == null) {
                return;
            }
            holder.bag.remove("thing " + thing);
            holder.destroyed.add("thing " + thing);
            if (isSold) {
                sold.put("thing " + thing, holder);
            }
        }

        private void buyBack(int thing) {
            final Holder seller = sold.remove("thing " + thing);
            if (seller != null) {
                seller.bag.add("thing " + thing);
                // What every holder owes the write-behind: a thing that is held is not gone.
                seller.destroyed.remove("thing " + thing);
            }
        }

        private Holder holderOf(int thing) {
            return holders.stream()
                    .filter(holder -> holder.bag.contains("thing " + thing))
                    .findFirst()
                    .orElse(null);
        }

        private void write(int job, Answer answered) {
            if (executor.isEmpty()) {
                return;
            }
            answer = answered;
            executor.remove(job % executor.size()).run();
            pass(0);
        }

        private void pass(int millis) {
            clock.advance(Duration.ofMillis(millis));
            loop.runPass(clock.gameMillis());
        }

        /** The database answers again, long enough for the last pause and two windows. */
        private void settle() {
            for (int second = 0; second < 90; second++) {
                while (!executor.isEmpty()) {
                    write(0, Answer.COMMITTED);
                }
                pass(1_000);
            }
        }

        private void assertSettles() {
            settle();
            final Map<String, UUID> held = new TreeMap<>();
            holders.forEach(holder -> holder.bag.forEach(thing -> held.put(thing, holder.id)));
            store.forEach(thing -> held.put(thing, STORE));
            final Map<String, UUID> inDatabase = new TreeMap<>();
            stored.forEach((thing, row) -> inDatabase.put(thing, row.owner()));
            assertThat(inDatabase).isEqualTo(held);

            final int before = failures;
            settle();
            assertThat(failures).as("saves that still fail").isEqualTo(before);
            assertThat(writeBehind.unsavedAge()).isZero();
        }

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            transaction.clear();
            transaction.putAll(stored);
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            if (answer != Answer.FAILED) {
                stored.clear();
                stored.putAll(transaction);
            }
            if (answer != Answer.COMMITTED) {
                throw new TransactionSystemException("no answer to the commit");
            }
        }

        @Override
        public void rollback(TransactionStatus status) {
            failures++;
        }
    }

    /** As the row of an item without a holder. */
    private record StoredThing(String thing, Market market) implements UnheldRow {
        @Override
        public UUID id() {
            return UUID.nameUUIDFromBytes(thing.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public Write freeze(boolean reconcile) {
            final long version = market.versions.get(thing);
            if (market.store.contains(thing)) {
                return () -> {
                    final Row stored = market.transaction.get(thing);
                    if (!reconcile && (stored == null ? 0 : stored.version()) != version) {
                        throw new OptimisticLockingFailureException(thing + " over " + stored);
                    }
                    final long next = (stored == null ? 0 : stored.version()) + 1;
                    market.transaction.put(thing, new Row(thing, Market.STORE, next));
                    return () -> market.versions.put(thing, next);
                };
            }
            if (!reconcile || version != 0) {
                return null;
            }
            return () -> {
                final Row stored = market.transaction.get(thing);
                return () -> {
                    if (stored != null && market.versions.get(thing) == 0) {
                        market.versions.put(thing, stored.version());
                    }
                };
            };
        }

        @Override
        public boolean equals(Object other) {
            return (other instanceof StoredThing row) && row.thing.equals(thing);
        }

        @Override
        public int hashCode() {
            return thing.hashCode();
        }
    }

    /** The rows of these holders and those asked for, whoever owns them. */
    private record Things(Market market) implements StoredTable<String, Row> {
        @Override
        public Collection<Row> read(Set<UUID> holders, Set<String> held) {
            return market.transaction.values().stream()
                    .filter(row -> holders.contains(row.owner()) || held.contains(row.thing()))
                    .toList();
        }

        @Override
        public UUID holderOf(Row row) {
            return row.owner();
        }

        @Override
        public String keyOf(Row row) {
            return row.thing();
        }
    }

    private static final class Holder implements Aggregate, MovableRows<String, Row>, PartWriter<Row> {
        private final UUID id;
        private final Market market;
        private final Set<String> bag = new TreeSet<>();
        private final Set<String> destroyed = new HashSet<>();
        private final AggregatePart<String, Row> part;

        private Holder(UUID id, Market market) {
            this.id = id;
            this.market = market;
            part = new AggregatePart<>(
                    "things",
                    Map.of(),
                    () -> Snapshot.of(rows()),
                    this,
                    new HolderReader<>(id, new Things(market)),
                    this,
                    () -> null);
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public String type() {
            return "holder";
        }

        @Override
        public List<AggregatePart<?, ?>> parts() {
            return List.of(part);
        }

        private Map<String, Row> rows() {
            final Map<String, Row> rows = new HashMap<>();
            bag.forEach(thing -> rows.put(thing, new Row(thing, id, market.versions.get(thing))));
            return rows;
        }

        @Override
        public Set<String> destroyed() {
            return destroyed;
        }

        @Override
        public Row storedRow(String thing) {
            final long version = market.versions.get(thing);
            return version == 0 ? null : new Row(thing, id, version);
        }

        @Override
        public Row rebase(Row memory, Row stored) {
            return new Row(memory.thing(), memory.owner(), stored == null ? 0 : stored.version());
        }

        @Override
        public boolean isGone(Row memory) {
            throw new AssertionError("Only a refused row asks for it");
        }

        @Override
        public List<Row> bases(Row memory, Row stored) {
            return List.of(memory);
        }

        /** As for items: a used one is no longer found, so it keeps its version. */
        @Override
        public void committed(Map<String, Row> written, Set<String> deleted) {
            written.forEach((thing, row) -> market.versions.put(thing, row.version()));
            deleted.stream().filter(this::exists).forEach(thing -> market.versions.put(thing, 0L));
        }

        private boolean exists(String thing) {
            return market.sold.containsKey(thing)
                    || market.store.contains(thing)
                    || market.holders.stream().anyMatch(holder -> holder.bag.contains(thing));
        }

        @Override
        public List<Row> insert(List<Row> rows) {
            return write(rows);
        }

        @Override
        public List<Row> update(List<Row> rows) {
            return write(rows);
        }

        /** As Spring Data saves: version 0 is an insert, any other one an update of the row with that version. */
        private List<Row> write(List<Row> rows) {
            final List<Row> written = new ArrayList<>();
            for (Row row : rows) {
                assertStored(row);
                final Row next = new Row(row.thing(), row.owner(), row.version() + 1);
                market.transaction.put(row.thing(), next);
                written.add(next);
            }
            return written;
        }

        @Override
        public void delete(Collection<Row> rows) {
            for (Row row : rows) {
                assertStored(row);
                market.transaction.remove(row.thing());
            }
        }

        private void assertStored(Row row) {
            final Row stored = market.transaction.get(row.thing());
            if ((stored == null ? 0 : stored.version()) != row.version()) {
                throw new OptimisticLockingFailureException(row + " over " + stored);
            }
        }
    }
}
