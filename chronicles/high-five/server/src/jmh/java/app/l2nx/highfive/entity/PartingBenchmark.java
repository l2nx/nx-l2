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
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.replication.Replication;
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

/** A crowd is sent away together, all of it in one go: one after another, or after everybody has stopped seeing the others. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 8)
@Measurement(iterations = 12)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@State(Scope.Thread)
public class PartingBenchmark {
    private static final int SIDE = 2_000;
    private static final int NEAR = 400;

    public enum Way {
        ONE_BY_ONE,
        TOGETHER
    }

    @Param({"10", "50", "500", "2500"})
    private int crowd;

    /** Who stays among them, for each hundred. */
    @Param({"0", "20", "50"})
    private int stay;

    /** Each has one, which goes with it. */
    @Param({"false", "true"})
    private boolean summons;

    @Param
    private Way way;

    private CrowdConnections connections;
    private final List<Player> all = new ArrayList<>();
    private final List<Player> sent = new ArrayList<>();
    private Loop previous;
    private MassWork previousWork;
    private long started;
    private long longest;

    /** Asked before and after each piece. Nothing waits for its turn, since no time passes: all of it goes in one pass. */
    private long pieces() {
        final long now = System.nanoTime();
        if (started == 0) {
            started = now;
        } else {
            longest = Math.max(longest, now - started);
            started = 0;
        }
        return 0;
    }

    @Setup
    public void setUp() {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC);
        ClockBridge.bindLoops(clock);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        previousWork = MassWork.swap(new MassWork(this::pieces));
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, 8);
        final SplittableRandom random = new SplittableRandom(42L);
        for (int i = 1; i <= crowd; i++) {
            final Player player = player(i, random);
            Bare.set(Player.class, player, "online", true);
            if (summons) {
                Bare.set(Player.class, player, "summon", summon(player));
            }
            all.add(player);
            if (i % 100 >= stay) {
                sent.add(player);
            }
        }
    }

    @Setup(Level.Invocation)
    public void meet() {
        all.forEach(player -> objectsOf(player).forEach(object -> {
            Bare.set(WorldObject.class, object, "spawned", true);
            object.getWorldRegion().addVisibleObject(object);
        }));
        for (Player viewer : all) {
            for (Player other : all) {
                for (Playable object : objectsOf(other)) {
                    if (object != viewer && !viewer.clientView().contains(object)) {
                        viewer.clientView().take(object);
                    }
                }
            }
        }
        for (int i = 0; crowd > NEAR && i < crowd; i++) {
            final Player shown = all.get(i);
            final List<Player> near = new ArrayList<>(NEAR);
            for (int k = 1; k <= NEAR; k++) {
                near.add(all.get((i + k) % crowd));
            }
            (shown.crowd() == null ? shown.becomeCrowd() : shown.crowd()).choose(near);
        }
        BenchmarkLoop.runInPass(
                () -> all.forEach(player -> Replication.emitToViewers(player, MovementStopped.of(player))));
        connections.drain();
        started = 0;
        longest = 0;
    }

    private List<Playable> objectsOf(Player player) {
        return player.hasSummon() ? List.of(player, player.getSummon()) : List.of(player);
    }

    @Benchmark
    public void sendAway() {
        BenchmarkLoop.runInPass(() -> {
            if (way == Way.TOGETHER) {
                Parting.sendAway(sent, _ -> true, this::leave);
            } else {
                sent.forEach(player -> MassWork.run(Kind.CROWD, () -> leave(player)));
            }
        });
    }

    private void leave(Player player) {
        for (Playable object : objectsOf(player)) {
            // As a teleport does.
            object.setSpawned(false);
            World.removeVisibleObject(object, object.getWorldRegion());
        }
    }

    @TearDown(Level.Invocation)
    public void check() {
        connections.drain();
        System.out.printf("%nLONGEST %d %d %s %s %d us%n", crowd, stay, summons, way, longest / 1_000);
        for (Player player : sent) {
            if (player.viewerCount() != 0 || !player.clientView().objects().isEmpty()) {
                throw new IllegalStateException(player.getObjectId() + " is still seen or sees somebody");
            }
        }
        final int others = all.size() - sent.size();
        for (Player player : all) {
            if (!sent.contains(player) && player.viewerCount() != others - 1) {
                throw new IllegalStateException(player.viewerCount() + " see one who stays, not " + (others - 1));
            }
        }
    }

    @TearDown
    public void tearDown() {
        connections.close();
        MassWork.swap(previousWork);
        BenchmarkLoop.swap(previous);
    }

    private Player player(int id, SplittableRandom random) {
        final Player player = Bare.of(Player.class);
        Bare.set(WorldObject.class, player, "objectId", id);
        Bare.set(WorldObject.class, player, "location", new Location(random.nextInt(SIDE), random.nextInt(SIDE), 0));
        Bare.set(WorldObject.class, player, "spawned", true);
        Bare.set(WorldObject.class, player, "worldRegion", World.regionAt(player));
        Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
        Bare.set(Player.class, player, "clientView", new ClientView(player));
        Bare.set(Player.class, player, "accessLevel", Bare.of(AccessLevel.class));
        return player;
    }

    private static Servitor summon(Player owner) {
        final Servitor summon = Bare.of(Servitor.class);
        Bare.set(WorldObject.class, summon, "objectId", 100_000 + owner.getObjectId());
        Bare.set(WorldObject.class, summon, "location", new Location(owner.getX(), owner.getY(), 0));
        Bare.set(WorldObject.class, summon, "worldRegion", owner.getWorldRegion());
        Bare.set(Summon.class, summon, "owner", owner);
        Bare.set(Creature.class, summon, "effectList", new EffectList(summon));
        return summon;
    }
}
