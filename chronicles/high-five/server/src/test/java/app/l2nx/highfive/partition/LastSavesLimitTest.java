/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LastSavesLimitTest {
    private static final PersistenceProperties LIMITS =
            new PersistenceProperties(Duration.ofSeconds(30), Duration.ofSeconds(60), Duration.ofSeconds(140));

    private final Queue<Runnable> executor = new ArrayDeque<>();
    private boolean over;
    private boolean allSaved;
    private LastSavesLimit limit;
    /** What happens while a transaction is open. */
    private Runnable inDatabase = () -> {};

    @BeforeEach
    void installTheWriter() {
        final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, executor::add, new SimpleMeterRegistry()));
    }

    /** Those of a save that never ran, which the next test would take for its own. */
    @AfterEach
    void endWhatIsInFlight() {
        WorldLoopExtension.runInPass(() -> {
            final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
            Set.copyOf(inFlight.aggregates()).forEach(inFlight::end);
        });
    }

    @Nested
    class Over {
        @Test
        void over_shouldNameWhatIsNotSaved_afterAMinuteWithoutACommit() {
            final UUID stored = register("stored", () -> Map.of("level", 2), new Rows());
            final UUID refused = register("refused", () -> Map.of("level", 2), refusing("no such column"));
            final UUID broken = register(
                    "broken",
                    () -> {
                        throw new IllegalStateException("half a row");
                    },
                    new Rows());
            begin();

            pass(59);
            assertThat(over).isFalse();
            pass(3);

            assertThat(over).isTrue();
            assertThat(allSaved).isFalse();
            assertThat(unsaved())
                    .containsExactlyInAnyOrder(
                            "Not saved: refused " + refused + ", rows [level]; the last failure:"
                                    + " java.lang.IllegalStateException: no such column",
                            "Not saved: broken " + broken + ", that cannot be read: java.lang.IllegalStateException:"
                                    + " half a row; the last failure: java.lang.IllegalStateException: half a row")
                    .noneMatch(line -> line.contains(stored.toString()));
        }

        @Test
        void over_shouldWaitForASlowDatabase_onlyUpToTheCeiling() {
            for (int i = 0; i < 20; i++) {
                register("slow", () -> Map.of("level", 2), new Rows());
            }
            begin();

            // One commit in 10 s.
            for (int i = 0; i < 13; i++) {
                executor.poll().run();
                advance(10);
            }
            assertThat(over).isFalse();
            executor.poll().run();
            advance(11);

            assertThat(over).isTrue();
            assertThat(unsaved()).hasSize(6);
            executor.forEach(Runnable::run);
            advance(1);
            assertThat(unsaved())
                    .as("unsaved once the queue of the writer has run")
                    .hasSize(6);
        }

        @Test
        void over_shouldWaitForTheAnswerOfTheDatabase_whenARowIsOnItsWay() {
            register("late", () -> Map.of("level", 2), new Rows());
            begin();
            inDatabase = () -> {
                advance(100);
                assertThat(over).isFalse();
            };

            executor.poll().run();
            advance(1);

            assertThat(allSaved).isTrue();
            assertThat(over).isFalse();
        }

        @Test
        void over_shouldCallAnOutcomeUnknown_whenTheDatabaseDoesNotAnswerUpToTheCeiling() {
            final UUID late = register("late", () -> Map.of("level", 2), new Rows());
            begin();
            inDatabase = () -> {
                advance(141);
                assertThat(over).isTrue();
                assertThat(unsaved())
                        .containsExactly("The outcome is unknown: late " + late
                                + ", rows [level]; the last failure: none of its own");
            };

            executor.poll().run();
        }

        @Test
        void over_shouldWriteNoEndOfAMove_thatStillWaits() {
            final Rows mine = new Rows();
            final Rows yours = new Rows();
            final UUID giver = register("giver", () -> Map.of("level", 2), mine);
            final UUID taker = register("taker", () -> Map.of("level", 2), yours);
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(giver);
                WorldPartition.writeBehind().link(List.of(giver, taker), List.of());
            });
            begin();

            pass(61);
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(giver));
            pass(10);

            assertThat(over).isTrue();
            assertThat(mine.written + yours.written).isZero();
        }

        @Test
        void over_shouldNotNameWhoeverIsSaved_thoughTheirRowsChangeWithTheTime() {
            final UUID online = register(
                    "online",
                    () -> Map.of("seconds", (int) (WorldPartition.loop().gameNow() / 1_000)),
                    new Rows());
            register("refused", () -> Map.of("level", 2), refusing("no such column"));
            begin();

            pass(62);

            assertThat(over).isTrue();
            assertThat(unsaved()).hasSize(1).noneMatch(line -> line.contains(online.toString()));
        }

        @Test
        void over_shouldKeepTheFailureOfTheDatabase_whenItsOwnEndFailsTheRest() {
            register("refused", () -> Map.of("level", 2), refusing("no such column"));
            register("late", () -> Map.of("level", 2), new Rows());
            begin();
            executor.poll().run();
            inDatabase = () -> advance(80);

            executor.poll().run();
            pass(10);

            assertThat(unsaved()).singleElement().asString().endsWith("no such column");
        }

        @Test
        void over_shouldNameATransactionInFlight_besideAGroupThatWaits() {
            final UUID mailbox = EntityIds.next();
            final UUID giver = register("giver", () -> Map.of("level", 2), new Rows());
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(mailbox);
                WorldPartition.inFlightAggregates().tryBegin(giver);
                WorldPartition.writeBehind().link(List.of(giver), List.of());
            });
            begin();

            pass(62);

            assertThat(over).isTrue();
            assertThat(unsaved())
                    .contains("The outcome is unknown: a transaction that changes rows of " + mailbox)
                    .hasSize(2);
        }

        @Test
        void over_shouldCallTheOutcomeUnknown_whenTheConnectionWasLost() {
            register("lost", () -> Map.of("level", 2), new Rows() {
                @Override
                public List<Integer> insert(List<Integer> rows) {
                    throw new DataAccessResourceFailureException("connection closed");
                }
            });
            begin();

            pass(62);

            assertThat(unsaved()).singleElement().asString().startsWith("The outcome is unknown: lost ");
        }

        private void pass(int seconds) {
            for (int i = 0; i < seconds; i++) {
                while (!executor.isEmpty()) {
                    executor.poll().run();
                }
                advance(1);
            }
        }
    }

    @Test
    void measure() {
        for (int round = 0; round < 3; round++) {
            for (int c = 0; c < 10_000; c++) {
                final Map<String, Integer> before = new java.util.HashMap<>();
                for (int i = 0; i < 200; i++) {
                    before.put(("row " + i).intern(), 1);
                }
                final Map<String, Integer> now = new java.util.HashMap<>(before);
                for (int i = 0; i < 50; i++) {
                    now.put(("row " + i).intern(), 2);
                }
                final List<AggregatePart<?, ?>> parts =
                        List.of(new AggregatePart<>("rows", before, () -> now, new Rows(), _ -> Map.of()));
                WorldLoopExtension.runInPass(() ->
                        WorldPartition.writeBehind().register(new Held(EntityIds.next(), "character", parts)));
            }
            begin();
            over = false;
            final long start = System.nanoTime();
            advance(61);
            System.out.println("GIVEUP over=" + over + " ms=" + (System.nanoTime() - start) / 1_000_000);
            endWhatIsInFlight();
            executor.clear();
            installTheWriter();
        }
    }

    @Nested
    class WaitingFor {
        @Test
        void waitingFor_shouldTellHowManySavesAreLeft_andTheLastFailure() {
            register("stored", () -> Map.of("level", 2), new Rows());
            register("refused", () -> Map.of("level", 2), refusing("connection refused"));
            begin();
            assertThat(line()).isEqualTo("The stop waits for 2 saves, at most 90 s more");

            executor.poll().run();
            executor.poll().run();
            advance(0);

            assertThat(line())
                    .isEqualTo("The stop waits for 1 saves, at most 90 s more; the last failure:"
                            + " java.lang.IllegalStateException: connection refused");
        }

        private String line() {
            return WorldLoopExtension.callInPass(() -> limit.waitingFor(90_000));
        }
    }

    private Rows refusing(String reason) {
        return new Rows() {
            @Override
            public List<Integer> insert(List<Integer> rows) {
                throw new IllegalStateException(reason);
            }
        };
    }

    private UUID register(String type, Supplier<Map<String, Integer>> rows, Rows writer) {
        final UUID id = EntityIds.next();
        final List<AggregatePart<?, ?>> parts =
                List.of(new AggregatePart<>("rows", Map.of(), rows, writer, _ -> Map.of()));
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().register(new Held(id, type, parts)));
        return id;
    }

    private void begin() {
        WorldLoopExtension.runInPass(() -> {
            limit = new LastSavesLimit(LIMITS, _ -> over = true);
            WorldPartition.writeBehind().saveAll(() -> {
                allSaved = true;
                limit.end();
            });
        });
    }

    private void advance(int seconds) {
        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds));
    }

    private List<String> unsaved() {
        return WorldLoopExtension.callInPass(limit::unsaved);
    }

    private record Held(UUID id, String type, List<AggregatePart<?, ?>> parts) implements Aggregate {}

    private class Rows implements PartWriter<Integer> {
        private int written;

        @Override
        public List<Integer> insert(List<Integer> rows) {
            inDatabase.run();
            written += rows.size();
            return rows;
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            return insert(rows);
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }
}
