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
import java.lang.reflect.Array;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.SplittableRandom;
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

/** What a player pays for a component, once per player of a crowd: one hot player would sit in the cache. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@State(Scope.Thread)
public class ComponentBenchmark {
    private static final int CROWD = 5_000;
    private static final ComponentKey<ComponentBenchmark> COMING = ComponentKey.of(ComponentBenchmark.class);
    private static final ComponentKey<Integer> OF_THE_FIRST_WORD = ComponentKey.of(Integer.class);
    private static final ComponentKey<Integer> OF_THE_LAST_WORD = ComponentKey.of(Integer.class);

    @Param({"4", "12", "24", "36"})
    private int others;

    private final Player[] players = new Player[CROWD];
    /** Of each player another one, so that neither the place nor the key can be guessed. */
    private final ComponentKey<?>[] asked = new ComponentKey<?>[CROWD];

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
            keys[i] = (ComponentKey<Object>) ComponentKey.of(types[i].arrayType());
            // Among all the keys of the server those of one player lie far apart.
            keys[i].number(i * 5);
        }
        COMING.number(91);
        OF_THE_FIRST_WORD.number(1);
        OF_THE_LAST_WORD.number(ComponentKey.MOST - 1);
        final SplittableRandom random = new SplittableRandom(42L);
        for (int i = 0; i < CROWD; i++) {
            players[i] = Bare.of(Player.class);
            asked[i] = keys[random.nextInt(others)];
            OF_THE_FIRST_WORD.attach(players[i], i);
            OF_THE_LAST_WORD.attach(players[i], i);
            for (int k = 0; k < others; k++) {
                keys[k].attach(players[i], Array.newInstance(types[k], 0));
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

    /** One the player has. */
    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void present(Blackhole hole) {
        for (int i = 0; i < CROWD; i++) {
            hole.consume(asked[i].get(players[i]));
        }
    }

    /** The place is counted from the first word on. */
    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void ofTheFirstWord(Blackhole hole) {
        for (Player player : players) {
            hole.consume(OF_THE_FIRST_WORD.get(player));
        }
    }

    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void ofTheLastWord(Blackhole hole) {
        for (Player player : players) {
            hole.consume(OF_THE_LAST_WORD.get(player));
        }
    }

    /** What comes and goes with each step of a walk. */
    @Benchmark
    @OperationsPerInvocation(CROWD)
    public void attachAndDetach() {
        for (Player player : players) {
            COMING.attach(player, this);
            COMING.detach(player);
        }
    }
}
