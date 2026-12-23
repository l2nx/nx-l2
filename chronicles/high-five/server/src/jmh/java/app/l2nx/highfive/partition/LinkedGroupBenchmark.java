/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.openjdk.jmh.annotations.AuxCounters;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * The passes of the world loop that start the linked save of a group or take its answer: the time is that of all of them,
 * {@code longestPass} that of the longest. After a failure the save compares every row with the database. The write itself
 * runs elsewhere and is not measured.
 * All members share one live player, so the caches are warmer than in a crowd. Run from the datapack directory.
 */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 15)
@Measurement(iterations = 15)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@org.openjdk.jmh.annotations.State(Scope.Thread)
public class LinkedGroupBenchmark {
    /** Longer than the first pause after a failed save, shorter than a save window. */
    private static final Duration AFTER_THE_PAUSE = Duration.ofMillis(1_500);

    /** The timers of the invocations before are still in the loop, and each member's window ends at a random moment of it. */
    private static final Duration NO_WINDOW_ENDS = Duration.ofDays(3_650);

    private static final Duration BETWEEN_PORTIONS = Duration.ofMillis(20);

    @Param({"50", "500", "2500"})
    public int members;

    @Param({"LIGHT", "HEAVY"})
    public Weight weight;

    @Param({"false", "true"})
    public boolean afterFailure;

    /** As {@code l2nx.persistence.linked-share}; with a day all is done in one pass. */
    @Param({"PT0.005S", "P1D"})
    public String linkedShare;

    @Param
    public Work measured;

    private final Queue<Runnable> writes = new ArrayDeque<>();
    private final List<Aggregate> group = new ArrayList<>();
    private final Database database = new Database();
    private CharacterFixture fixture;
    private InFlightAggregates inFlight;

    public enum Work {
        STARTS_THE_SAVE,
        TAKES_THE_ANSWER
    }

    public enum Weight {
        LIGHT(50, 140, 60),
        HEAVY(200, 200, 800);

        private final int skillsPerClass;
        private final int inventoryItems;
        private final int warehouseItems;

        Weight(int skillsPerClass, int inventoryItems, int warehouseItems) {
            this.skillsPerClass = skillsPerClass;
            this.inventoryItems = inventoryItems;
            this.warehouseItems = warehouseItems;
        }
    }

    @Setup
    public void setUp() {
        fixture = new CharacterFixture(weight.skillsPerClass, weight.inventoryItems, weight.warehouseItems);
        fixture.open();
        for (int i = 0; i < members; i++) {
            group.add(new Member(EntityIds.next(), fixture.savedParts()));
        }
    }

    @Setup(Level.Invocation)
    public void link() {
        writes.clear();
        fixture.change();
        database.down = afterFailure;
        database.commits = 0;
        inFlight = new InFlightAggregates();
        final WriteBehind writeBehind = new WriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), database, writes::add, new SimpleMeterRegistry()),
                inFlight,
                fixture.loop(),
                NO_WINDOW_ENDS,
                Duration.parse(linkedShare),
                new SimpleMeterRegistry());
        group.forEach(writeBehind::register);
        writeBehind.link(group.stream().map(Aggregate::id).toList(), List.of());
        if (afterFailure) {
            passUntil(() -> !writes.isEmpty());
            writes.remove().run();
            pass();
            fixture.clock().advance(AFTER_THE_PAUSE);
            database.down = false;
        }
        if (!writes.isEmpty()) {
            throw new IllegalStateException("The save has started before it is measured");
        }
        if (measured == Work.TAKES_THE_ANSWER) {
            passUntil(() -> !writes.isEmpty());
            writes.remove().run();
        }
    }

    @TearDown(Level.Invocation)
    public void check() {
        final int saves = measured == Work.STARTS_THE_SAVE ? writes.size() : database.commits;
        if (saves != 1) {
            throw new IllegalStateException(saves + " saves, not one");
        }
        if (measured == Work.TAKES_THE_ANSWER) {
            final List<String> left = group.stream()
                    .flatMap(member -> member.parts().stream())
                    .filter(part -> !part.changes().isEmpty())
                    .map(AggregatePart::table)
                    // The time in the game goes on from one portion to the next.
                    .filter(table -> !table.equals("characters"))
                    .toList();
            if (!left.isEmpty()) {
                throw new IllegalStateException(left.size() + " parts are still to be saved: " + Set.copyOf(left));
            }
        }
    }

    @TearDown
    public void tearDown() {
        fixture.close();
    }

    @Benchmark
    public void save(LongestPass passes) {
        passes.longestPass = measured == Work.STARTS_THE_SAVE
                ? passUntil(() -> !writes.isEmpty())
                : passUntil(() -> !inFlight.isInFlight(group.getLast().id()));
    }

    /** @return the longest pass in ms */
    private double passUntil(BooleanSupplier done) {
        long longest = 0;
        while (!done.getAsBoolean()) {
            final long startedAt = System.nanoTime();
            final long cpuAt = CPU.getCurrentThreadCpuTime();
            pass();
            final long took = System.nanoTime() - startedAt;
            final long cpu = CPU.getCurrentThreadCpuTime() - cpuAt;
            if (took > 20_000_000) {
                System.out.printf("LONGPASS wall %.1f cpu %.1f uptime %.3f%n", took / 1e6, cpu / 1e6,
                        java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 1e3);
            }
            longest = Math.max(longest, took);
            fixture.clock().advance(BETWEEN_PORTIONS);
        }
        return longest / 1e6;
    }

    private static final java.lang.management.ThreadMXBean CPU =
            java.lang.management.ManagementFactory.getThreadMXBean();

    private void pass() {
        fixture.loop().runPass(fixture.clock().gameMillis());
    }

    @AuxCounters(AuxCounters.Type.EVENTS)
    @org.openjdk.jmh.annotations.State(Scope.Thread)
    public static class LongestPass {
        public double longestPass;
    }

    private record Member(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private static final class Database implements PlatformTransactionManager {
        private boolean down;
        private int commits;

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            if (down) {
                throw new DataAccessResourceFailureException("no database");
            }
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            commits++;
        }

        @Override
        public void rollback(TransactionStatus status) {
            throw new IllegalStateException("the write failed");
        }
    }
}
