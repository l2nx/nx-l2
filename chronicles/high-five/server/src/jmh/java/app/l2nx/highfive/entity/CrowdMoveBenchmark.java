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
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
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
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import org.springframework.util.unit.DataSize;

/**
 * One of a crowd goes, and one comes while so many come that it is shown in turns. Everybody sees everybody, on eight event loops.
 * Without the hand-over to the sockets; the first look itself is measured by {@code NewcomerBenchmark}.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 3)
@Measurement(iterations = 5, time = 3)
@State(Scope.Thread)
public class CrowdMoveBenchmark {
    private static final int SIDE = 2_000;

    public enum Move {
        DEPART,
        ARRIVE_FOR_TURNS
    }

    @Param({"500", "2500"})
    private int crowd;

    @Param({"8", "64"})
    private int eventLoops;

    @Param
    private Move move;

    private CrowdConnections connections;
    private final List<Player> others = new ArrayList<>();
    private Loop previous;
    private MassWork previousWork;
    private ViewFilling previousFilling;
    private Player one;
    private WorldRegion region;

    @Setup
    public void setUp() {
        final Loop loop = new Loop(
                PartitionRuntime.WORLD,
                new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC),
                1L,
                EngineProperties.defaults(),
                new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        previousFilling = Replication.swapFilling(new ViewFilling(
                ViewProperties.builder()
                        .fillRate(DataSize.ofMegabytes(36))
                        .unsentLimit(DataSize.ofKilobytes(512))
                        .build(),
                Duration.ofMillis(10),
                () -> 0));
        final long[] nanos = {0};
        previousWork = MassWork.swap(new MassWork(() -> nanos[0]));
        MassWork.run(Kind.PLAYER, () -> nanos[0] += Duration.ofSeconds(1).toNanos());
        for (int i = 0; i < 200; i++) {
            MassWork.run(Kind.PLAYER, () -> {});
        }
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, eventLoops);
        final SplittableRandom random = new SplittableRandom(42L);
        one = player(0, random);
        region = one.getWorldRegion();
        for (int i = 1; i <= crowd; i++) {
            final Player other = player(i, random);
            region.addVisibleObject(other);
            for (Player earlier : others) {
                earlier.clientView().take(other);
                other.clientView().take(earlier);
            }
            others.add(other);
        }
    }

    private Player player(int id, SplittableRandom random) {
        final Player player = Bare.of(Player.class);
        Bare.set(WorldObject.class, player, "objectId", id);
        Bare.set(WorldObject.class, player, "location", new Location(random.nextInt(SIDE), random.nextInt(SIDE), 0));
        Bare.set(WorldObject.class, player, "spawned", true);
        Bare.set(WorldObject.class, player, "worldRegion", World.regionAt(player));
        Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
        Bare.set(Player.class, player, "clientView", new ClientView(player, id));
        Bare.set(Player.class, player, "accessLevel", Bare.of(AccessLevel.class));
        return player;
    }

    @Setup(Level.Invocation)
    public void comeBackOrLeave() {
        if (move == Move.DEPART) {
            region.addVisibleObject(one);
            for (Player other : others) {
                other.clientView().take(one);
                one.clientView().take(other);
            }
        } else {
            World.removeVisibleObject(one, region);
            others.forEach(other -> Bare.set(ClientView.class, other.clientView(), "waiting", false));
        }
    }

    @Benchmark
    public void move() {
        if (move == Move.DEPART) {
            BenchmarkLoop.runInPass(() -> World.removeVisibleObject(one, region));
        } else {
            BenchmarkLoop.runInPass(() -> {
                region.addVisibleObject(one);
                World.addVisibleObject(one, region);
            });
        }
    }

    @TearDown(Level.Invocation)
    public void write() {
        final int reached = connections.drain();
        // Without this an empty view would pass for a fast one.
        if (move == Move.DEPART && reached != crowd + 1) {
            throw new IllegalStateException(reached + " of " + crowd + " learnt of the departure");
        }
    }

    @TearDown
    public void tearDown() {
        connections.close();
        MassWork.swap(previousWork);
        Replication.swapFilling(previousFilling);
        BenchmarkLoop.swap(previous);
    }
}
