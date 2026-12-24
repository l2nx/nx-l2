/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;

/** What a player who watches no movie pays for the question, once per player of a crowd: one hot player would sit in the cache. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@State(Scope.Thread)
public class AbsentComponentBenchmark {
    private static final int CROWD = 5_000;

    @Param({"4", "12", "24", "36"})
    private int others;

    private final Player[] players = new Player[CROWD];

    @Setup
    public void setUp() {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC);
        ClockBridge.bindLoops(clock);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        BenchmarkLoop.swap(loop);
        final Class<?>[] types = {
            Integer.class,
            Long.class,
            Short.class,
            Byte.class,
            Double.class,
            Float.class,
            Character.class,
            Boolean.class,
            String.class,
            Thread.class,
            Object.class,
            Number.class,
            Math.class,
            Process.class,
            Runtime.class,
            Record.class,
            Enum.class,
            System.class,
            Package.class,
            Module.class,
            Throwable.class,
            Error.class,
            Void.class,
            Class.class,
            StringBuilder.class,
            StringBuffer.class,
            ThreadGroup.class,
            ClassLoader.class,
            ProcessBuilder.class,
            StackWalker.class,
            StrictMath.class,
            ThreadLocal.class,
            Exception.class,
            RuntimeException.class,
            InterruptedException.class,
            Iterable.class
        };
        @SuppressWarnings("unchecked")
        final ComponentKey<Object>[] keys = new ComponentKey[others];
        for (int i = 0; i < others; i++) {
            keys[i] = (ComponentKey<Object>) ComponentKey.of(types[i]);
        }
        for (int i = 0; i < CROWD; i++) {
            players[i] = Bare.of(Player.class);
            for (ComponentKey<Object> key : keys) {
                key.attach(players[i], key);
            }
        }
    }

    /** The bound: nothing asks for less. */
    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void field(Blackhole hole) {
        for (Player player : players) {
            hole.consume(player.isTeleporting());
        }
    }

    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void component(Blackhole hole) {
        for (Player player : players) {
            hole.consume(Movies.isWatching(player));
        }
    }
}
