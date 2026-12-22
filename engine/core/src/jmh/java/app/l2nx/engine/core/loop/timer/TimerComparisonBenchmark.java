/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import app.l2nx.engine.core.loop.RespawnDelay;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/**
 * Cost of one {@link TimerQueue} timer with {@code live} respawn-like timers pending in steady state, about
 * {@code live / 300} of them due per second. Virtual time moves 1 ms per {@link #scheduleAndFire}, one pass of
 * {@link #PASS_MILLIS} ms per batch, and stands still in the cancel-only benchmarks.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class TimerComparisonBenchmark {
    static final int BATCH = 1_000;
    static final int PASS_MILLIS = 5;
    private static final RespawnDelay BACKGROUND = RespawnDelay.builder()
            .minMillis(TimeUnit.SECONDS.toMillis(1))
            .maxMillis(TimeUnit.MINUTES.toMillis(10))
            .build();

    @Benchmark
    public int scheduleAndFire(Timers state) {
        state.now++;
        state.queue.schedule(state.now, Timers.SPEC);
        return state.queue.runDue(null, state.now, state.now, Long.MIN_VALUE, _ -> false);
    }

    @Benchmark
    @OperationsPerInvocation(BATCH)
    public int batch(Timers state) {
        final long from = state.now;
        for (int i = 0; i < BATCH; i++) {
            state.queue.schedule(from + 1 + i % PASS_MILLIS, Timers.SPEC);
        }
        state.now = from + PASS_MILLIS;
        return state.queue.runDue(null, state.now, state.now, Long.MIN_VALUE, _ -> false);
    }

    @Benchmark
    @OperationsPerInvocation(BATCH)
    public int batchWithCancels(Timers state) {
        final long from = state.now;
        final TimerEntry[] entries = state.entries;
        for (int i = 0; i < BATCH; i++) {
            entries[i] = state.queue.schedule(from + 1 + i % PASS_MILLIS, Timers.SPEC);
        }
        for (int i = 0; i < BATCH; i += 2) {
            state.queue.cancel(entries[i]);
        }
        state.now = from + PASS_MILLIS;
        return state.queue.runDue(null, state.now, state.now, Long.MIN_VALUE, _ -> false);
    }

    @Benchmark
    public TimerEntry cancelAndScheduleAnew(Timers state) {
        final int one = state.random.nextInt(state.live);
        state.queue.cancel(state.waiting[one]);
        state.waiting[one] = state.queue.schedule(BACKGROUND.first(state.random), Timers.SPEC);
        return state.waiting[one];
    }

    /** A regeneration of 3 s that starts and stops: near the top of the heap, so the entry that takes its place sinks far. */
    @Benchmark
    public boolean scheduleSoonAndCancel(Timers state) {
        return state.queue.cancel(state.queue.schedule(state.random.nextInt(3_000), Timers.SPEC));
    }

    @State(Scope.Thread)
    public static class Timers {
        static final TimerSpec SPEC =
                TimerSpec.builder().handler((loop, entry) -> {}).build();

        @Param({"1000", "100000", "1000000"})
        public int live;

        TimerQueue queue;
        long now;
        final TimerEntry[] entries = new TimerEntry[BATCH];
        TimerEntry[] waiting;
        final SplittableRandom random = new SplittableRandom(1);
        private final TimerSpec background = TimerSpec.builder()
                .handler(
                        (loop, entry) -> queue.schedule(entry.getDeadline() + BACKGROUND.next(random), this.background))
                .build();

        // Per trial: re-arming keeps the population steady, so iterations need no fresh queue.
        @Setup(Level.Trial)
        public void setUp() {
            queue = new TimerQueue((phase, source, failure) -> {
                throw new IllegalStateException(failure);
            });
            now = 0;
            waiting = new TimerEntry[live];
            for (int i = 0; i < live; i++) {
                waiting[i] = queue.schedule(BACKGROUND.first(random), background);
            }
        }
    }
}
