/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** A skill with a limit of ten in the middle of a crowd that is all in its range. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@State(Scope.Thread)
public class ReachBenchmark {
    private static final int CROWD = 2_500;
    private static final int SIDE = 400;
    private static final int RANGE = 1_000;
    private static final int LIMIT = 10;

    /** One of how many counts: with 1,000 nearly the whole crowd is asked. */
    @Param({"1", "1000"})
    private int oneOf;

    private Loop previous;
    private Player caster;
    private Predicate<WorldObject> counts;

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
        caster = player(0, random);
        for (int i = 1; i <= CROWD; i++) {
            player(i, random);
        }
        counts = object -> object.getObjectId() % oneOf == 0;
    }

    private static Player player(int id, SplittableRandom random) {
        final Player player = Bare.of(Player.class);
        Bare.set(WorldObject.class, player, "objectId", id);
        Bare.set(WorldObject.class, player, "location", new Location(random.nextInt(SIDE), random.nextInt(SIDE), 0));
        Bare.set(WorldObject.class, player, "spawned", true);
        final WorldRegion region = World.regionAt(player);
        Bare.set(WorldObject.class, player, "worldRegion", region);
        region.addVisibleObject(player);
        return player;
    }

    @TearDown
    public void tearDown() {
        BenchmarkLoop.swap(previous);
    }

    /** What every skill with an area begins with. */
    @Benchmark
    public List<Player> walk() {
        return World.getVisibleObjectsInRange(caster, Player.class, RANGE);
    }

    /** Whoever comes first in the walk. */
    @Benchmark
    public List<WorldObject> first() {
        final List<WorldObject> chosen = new ArrayList<>();
        for (Player player : World.getVisibleObjectsInRange(caster, Player.class, RANGE)) {
            if (counts.test(player)) {
                chosen.add(player);
                if (chosen.size() >= LIMIT) {
                    break;
                }
            }
        }
        return chosen;
    }

    @Benchmark
    public List<WorldObject> nearest() {
        final List<WorldObject> chosen = new ArrayList<>();
        Reach.fill(chosen, caster, World.getVisibleObjectsInRange(caster, Player.class, RANGE), LIMIT, null, counts);
        return chosen;
    }

    /** Against a sort of the whole crowd. */
    @Benchmark
    public List<WorldObject> nearestBySort() {
        final List<Player> inRange = World.getVisibleObjectsInRange(caster, Player.class, RANGE);
        inRange.sort(Comparator.comparingDouble(caster::calculateDistance3D));
        final List<WorldObject> chosen = new ArrayList<>();
        for (Player player : inRange) {
            if (counts.test(player)) {
                chosen.add(player);
                if (chosen.size() >= LIMIT) {
                    break;
                }
            }
        }
        return chosen;
    }
}
