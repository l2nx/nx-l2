/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p267.GameXorKeys;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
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
import sun.reflect.ReflectionFactory;

/**
 * What the sight of NPCs costs the world loop: the frames are made and handed over, the event loops write them outside the measured time.
 *
 * <p>The viewers are real players without their constructor, each with a real connection.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(value = 1, jvmArgs = "-Xmx3g")
@State(Scope.Thread)
public class NpcSightBenchmark {
    private static final int AROUND_A_PLACE = 500;

    @Param({"1", "100", "2500"})
    private int viewers;

    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final List<Npc> npcs = new ArrayList<>();
    private Loop previous;
    private FixedClockBinding clockBinding;

    @Setup
    public void setUp() {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        final SplittableRandom random = new SplittableRandom(42L);
        clockBinding = FixedClockBinding.bind(clock, () -> random);
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        new InstanceManager();
        // The speeds are calculated from the table of the basic stats.
        ServerConfig.DATAPACK_ROOT = new File("../datapack");

        final P267Adapter adapter = new P267Adapter(new P267Mappers(List.of(), List.of(new ReplicationMappers())));
        final AccessLevel user = bare(AccessLevel.class);
        for (int i = 0; i < viewers; i++) {
            final Player player = bare(Player.class);
            set(WorldObject.class, player, "objectId", i + 1);
            set(WorldObject.class, player, "location", new Location(i, 0, 0));
            set(Player.class, player, "client", client(adapter));
            set(Player.class, player, "accessLevel", user);
            players.add(player);
        }
        for (int i = 0; i < AROUND_A_PLACE; i++) {
            npcs.add(monster(i));
        }
    }

    private GameClient client(P267Adapter adapter) {
        final GameFrameCipher cipher = GameFrameCipher.server();
        final byte[] key = GameXorKeys.random();
        cipher.setKey(key);
        final OutboundQueue outbound = new OutboundQueue(cipher, NetworkProperties.defaults(), NetworkMetrics.noop());
        final EmbeddedChannel channel = TestChannels.embedded(outbound);
        final GameConnection connection =
                new GameConnection(channel, cipher, outbound, NetworkMetrics.noop(), NetworkProperties.defaults());
        channel.attr(GameConnection.KEY).set(connection);
        final GameClient client = new GameClient(connection);
        final Session session = bare(Session.class);
        session.bindPort(new GameClientAdapter(connection));
        connection.bind(session, client);
        connection.accept(adapter, 267);
        connection.outbound().send(adapter.keyFrame(channel.alloc(), key));
        channels.add(channel);
        return client;
    }

    private Monster monster(int id) {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 20_545 + id, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        final Monster monster = new Monster(template) {
            // The zones are a file of the datapack; asking them is left out on both sides.
            @Override
            public boolean isInsideZone(ZoneId zone) {
                return false;
            }

            @Override
            public void forEachViewer(Consumer<Player> action) {
                players.forEach(action);
            }

            // Every embedded channel has an event loop of its own, so nothing is saved by grouping: the upper end.
            @Override
            public void forEachViewerPort(Consumer<ClientPort> action) {
                for (Player player : players) {
                    action.accept(player.getPort());
                }
            }
        };
        set(WorldObject.class, monster, "location", new Location(id, id, 0));
        return monster;
    }

    @TearDown(Level.Invocation)
    public void write() {
        for (EmbeddedChannel channel : channels) {
            channel.flush();
            channel.runPendingTasks();
            channel.releaseOutbound();
        }
    }

    @TearDown
    public void tearDown() {
        channels.forEach(EmbeddedChannel::finishAndReleaseAll);
        clockBinding.close();
        BenchmarkLoop.swap(previous);
    }

    /** One NPC changes, all its viewers are told. */
    @Benchmark
    public void change() {
        npcs.getFirst().broadcastInfo();
    }

    /** One player arrives where 500 NPCs stand. */
    @Benchmark
    public void arrival() {
        final Player arriving = players.getFirst();
        for (Npc npc : npcs) {
            npc.sendInfo(arriving);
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
