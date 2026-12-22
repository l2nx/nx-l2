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
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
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
import sun.reflect.ReflectionFactory;

/**
 * One choice of the viewers that see a player whole, with 2,500 players who all have each other in view, and 7,500 more spread over the world.
 *
 * <p>The players are real objects without their constructor: the call of a mock costs more than what is measured, and
 * their views have to be as large as in a crowd, about 120 MB, so that they do not fit the cache.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(value = 1, jvmArgs = "-Xmx2g")
@State(Scope.Thread)
public class CrowdChoiceBenchmark {
    private static final int ONLINE = 10_000;
    private static final int CROWD = 2_500;
    private static final int NEAR = 400;
    private static final int RING = 650;

    private final List<Player> players = new ArrayList<>(ONLINE);
    private final CrowdGrid grid = new CrowdGrid();
    private final ReferenceLinkedOpenHashSet<Player> chosen = new ReferenceLinkedOpenHashSet<>(2 * NEAR);
    private final long[][] viewers = new long[CROWD][(ONLINE + Long.SIZE - 1) / Long.SIZE];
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

        final SplittableRandom random = new SplittableRandom(42);
        final GameClient client = bare(GameClient.class);
        final AccessLevel user = bare(AccessLevel.class);
        for (int id = 0; id < ONLINE; id++) {
            final int spread = id < CROWD ? RING : 100_000;
            final Player player = bare(Player.class);
            set(WorldObject.class, player, "objectId", id);
            set(
                    WorldObject.class,
                    player,
                    "location",
                    new Location(random.nextInt(-spread, spread), random.nextInt(-spread, spread), 0));
            set(Player.class, player, "client", client);
            set(Player.class, player, "accessLevel", user);
            set(Player.class, player, "clientView", new ClientView(player));
            set(Creature.class, player, "status", new PlayerStatus(player));
            players.add(player);
        }
        for (int shown = 0; shown < CROWD; shown++) {
            for (int viewer = 0; viewer < CROWD; viewer++) {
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

    @Benchmark
    public Collection<Player> choose() {
        final Player shown = nextShown();
        chosen.clear();
        new WholeViewers(shown).choose(grid, NEAR, 0, chosen);
        return chosen;
    }

    /** What {@link #choose} asks the views of the candidates, asked of a bit at the shown player instead. */
    @Benchmark
    public Collection<Player> nearestByBit() {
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

    @Benchmark
    public Collection<Player> nearestByView() {
        final Player shown = nextShown();
        chosen.clear();
        grid.nearest(shown, NEAR, viewer -> viewer.clientView().contains(shown), chosen);
        return chosen;
    }

    // In no order the caches could learn: 1,009 has no factor in common with 2,500.
    private Player nextShown() {
        next = (next + 1_009) % CROWD;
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

    private static <T> T bare(Class<T> type) {
        try {
            return type.cast(ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                    .newInstance());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Class<?> owner, Object target, String name, Object value) {
        try {
            final Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
