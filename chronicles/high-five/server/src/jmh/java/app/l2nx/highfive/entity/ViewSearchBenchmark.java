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
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** One search for the nearest players a client has not been shown, in a crowd of 2,500. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@State(Scope.Thread)
public class ViewSearchBenchmark {
    private static final int CROWD = 2_500;
    private static final int SIDE = 2_000;

    private final List<Playable> found = new ArrayList<>();
    private Loop previous;
    private Player viewer;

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
        final SplittableRandom random = new SplittableRandom(42L);
        viewer = player(0, random);
        for (int i = 1; i <= CROWD; i++) {
            player(i, random);
        }
    }

    private static Player player(int id, SplittableRandom random) {
        final Player player = Bare.of(Player.class);
        Bare.set(WorldObject.class, player, "objectId", id);
        Bare.set(WorldObject.class, player, "location", new Location(random.nextInt(SIDE), random.nextInt(SIDE), 0));
        Bare.set(WorldObject.class, player, "spawned", true);
        Bare.set(Player.class, player, "clientView", new ClientView(player, id));
        Bare.set(Player.class, player, "client", Bare.of(GameClient.class));
        Bare.set(Player.class, player, "accessLevel", Bare.of(AccessLevel.class));
        final WorldRegion region = World.regionAt(player);
        Bare.set(WorldObject.class, player, "worldRegion", region);
        region.addVisibleObject(player);
        return player;
    }

    @TearDown
    public void tearDown() {
        BenchmarkLoop.swap(previous);
    }

    @Benchmark
    public List<Playable> search() {
        found.clear();
        World.findUnseen(viewer, 400, found);
        return found;
    }
}
