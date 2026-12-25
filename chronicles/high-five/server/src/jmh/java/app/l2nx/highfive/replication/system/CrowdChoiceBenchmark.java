/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.ChosenViewers;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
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

/**
 * One choice of the viewers that see a player whole, with a crowd whose players all have each other in view, and others spread over the
 * world, 10,000 together.
 *
 * <p>The players are real objects without their constructor: the call of a mock costs more than what is measured, and
 * their views have to be as large as in a crowd, about 120 MB, so that they do not fit the cache.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@State(Scope.Thread)
public class CrowdChoiceBenchmark {
    private static final int ONLINE = 10_000;
    private static final int NEAR = 400;

    /** Where the crowd stands: so close that a few cells hold everybody, or as spread as in a siege, with empty cells between. */
    @RequiredArgsConstructor
    public enum Place {
        RING(2_500, 650),
        SIEGE(1_000, 2_000);

        private final int crowd;
        private final int spread;
    }

    @Param
    private Place place;

    private final List<Player> players = new ArrayList<>(ONLINE);
    private final CrowdGrid grid = new CrowdGrid();
    private final ChosenViewers chosen = new ChosenViewers();
    private long[][] viewers;
    private Loop previous;
    private int next;

    // JMH runs a thread-scoped setup on the benchmark thread, which so owns the world loop.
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

        final int crowd = place.crowd;
        viewers = new long[crowd][(ONLINE + Long.SIZE - 1) / Long.SIZE];
        final SplittableRandom random = new SplittableRandom(42);
        final GameClient client = Bare.of(GameClient.class);
        final AccessLevel user = Bare.of(AccessLevel.class);
        for (int id = 0; id < ONLINE; id++) {
            final int spread = id < crowd ? place.spread : 100_000;
            final Player player = Bare.of(Player.class);
            Bare.set(WorldObject.class, player, "objectId", id);
            Bare.set(
                    WorldObject.class,
                    player,
                    "location",
                    new Location(random.nextInt(-spread, spread), random.nextInt(-spread, spread), 0));
            Bare.set(Player.class, player, "client", client);
            Bare.set(Player.class, player, "accessLevel", user);
            final ClientView view = new ClientView(player, id);
            Bare.set(ClientView.class, view, "number", id);
            Bare.set(Player.class, player, "clientView", view);
            Bare.set(Creature.class, player, "status", new PlayerStatus(player));
            players.add(player);
        }
        for (int shown = 0; shown < crowd; shown++) {
            for (int viewer = 0; viewer < crowd; viewer++) {
                if (shown != viewer) {
                    objects(players.get(viewer)).add(players.get(shown));
                    viewers[shown][viewer / Long.SIZE] |= 1L << viewer;
                }
            }
        }
        grid.refill(players);
    }

    @TearDown
    public void tearDown() {
        BenchmarkLoop.swap(previous);
    }

    @Benchmark
    public void refill() {
        grid.refill(players);
    }

    /** What {@code Crowd} does: a bit at the shown player. */
    @Benchmark
    public ChosenViewers nearestByBit() {
        final Player shown = nextShown();
        final long[] seenBy = viewers[shown.getObjectId()];
        chosen.clear();
        grid.nearest(
                shown,
                NEAR,
                viewer -> (seenBy[viewer.getObjectId() / Long.SIZE] & (1L << viewer.getObjectId())) != 0,
                chosen);
        return chosen;
    }

    /** Rejected: a question to the view of each viewer. */
    @Benchmark
    public ChosenViewers nearestByView() {
        final Player shown = nextShown();
        chosen.clear();
        grid.nearest(shown, NEAR, viewer -> viewer.clientView().contains(shown), chosen);
        return chosen;
    }

    // In no order the caches could learn: 1,009 has no factor in common with 2,500 or 1,000.
    private Player nextShown() {
        next = (next + 1_009) % place.crowd;
        return players.get(next);
    }

    @SuppressWarnings("unchecked")
    private static Collection<WorldObject> objects(Player viewer) {
        try {
            final Field field = ClientView.class.getDeclaredField("objects");
            field.setAccessible(true);
            return (Collection<WorldObject>) field.get(viewer.clientView());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
