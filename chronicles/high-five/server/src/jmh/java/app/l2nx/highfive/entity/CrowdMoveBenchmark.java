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
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.network.channel.outbound.OutboundLane;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.DefaultEventLoop;
import java.lang.reflect.Field;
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
import sun.reflect.ReflectionFactory;

/**
 * One of a crowd goes, and one comes while so many come that it is shown in turns. Everybody sees everybody.
 * Without the hand-over to the sockets; the first look itself is measured by {@code NewcomerBenchmark}.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(value = 1, jvmArgsAppend = "-Xmx6g")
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

    // Each has a group of viewers of its own. 64 is the default of Netty on 32 threads.
    @Param({"8", "64"})
    private int eventLoops;

    @Param
    private Move move;

    private final P267Adapter adapter = P267Benchmarks.replication();
    private final List<Player> others = new ArrayList<>();
    private final List<Lane> lanes = new ArrayList<>();
    private Loop previous;
    private MassWork previousWork;
    private ViewFilling previousFilling;
    private Player one;
    private WorldRegion region;
    private final long[] written = {0};
    private long departures;

    /** Writes what goes to one client alone, as the clearing of its view does. */
    private record Port(P267Adapter adapter, GameClient client, long[] written) implements ClientPort {
        @Override
        public void emit(ViewEvent event) {
            written[0]++;
            adapter.serialize(event, client, UnpooledByteBufAllocator.DEFAULT).forEach(ByteBuf::release);
        }

        @Override
        public void emitShared(Broadcast broadcast) {
            if (broadcast.event() instanceof Despawned) {
                emit(broadcast.event());
            }
        }

        @Override
        public void emitAndClose(ViewEvent event) {}

        @Override
        public void legacy(LegacyPacket packet) {}

        @Override
        public void legacyAndClose(LegacyPacket packet) {}
    }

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
        for (int i = 0; i < eventLoops; i++) {
            final OutboundLane eventLoop = bare(OutboundLane.class);
            set(OutboundLane.class, eventLoop, "eventLoop", new DefaultEventLoop());
            lanes.add(new Lane(eventLoop, adapter));
        }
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
        final Player player = bare(Player.class);
        set(WorldObject.class, player, "objectId", id);
        set(WorldObject.class, player, "location", new Location(random.nextInt(SIDE), random.nextInt(SIDE), 0));
        set(WorldObject.class, player, "spawned", true);
        set(WorldObject.class, player, "worldRegion", World.regionAt(player));
        final ClientView view = new ClientView(player);
        set(ClientView.class, view, "lane", lanes.get(id % lanes.size()));
        set(Player.class, player, "clientView", view);
        final GameClient client = bare(GameClient.class);
        final GameConnection connection = bare(GameConnection.class);
        final Session session = bare(Session.class);
        session.bindPort(new Port(adapter, client, written));
        set(GameConnection.class, connection, "session", session);
        set(GameClient.class, client, "connection", connection);
        set(Player.class, player, "client", client);
        set(Player.class, player, "accessLevel", bare(AccessLevel.class));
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
            others.forEach(other -> set(ClientView.class, other.clientView(), "waiting", false));
        }
    }

    @Benchmark
    public void move() {
        if (move == Move.DEPART) {
            World.removeVisibleObject(one, region);
            departures++;
        } else {
            region.addVisibleObject(one);
            World.addVisibleObject(one, region);
        }
    }

    @TearDown
    public void tearDown() {
        // Without this an empty view would pass for a fast one.
        if (move == Move.DEPART && written[0] < departures * crowd) {
            throw new IllegalStateException(written[0] + " despawns in " + departures + " departures of " + crowd);
        }
        MassWork.swap(previousWork);
        Replication.swapFilling(previousFilling);
        BenchmarkLoop.swap(previous);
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
