/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.Session;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p267.GameXorKeys;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import sun.reflect.ReflectionFactory;

/**
 * The start of a siege with 2,500 players in one place, for one of them: times 2,500 it is the whole.
 *
 * <p>The players and the castle are real objects without their constructor, each viewer has a real connection. The event loops write outside the measured time.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(value = 1, jvmArgs = "-Xmx3g")
@State(Scope.Thread)
public class RelationBenchmark {
    private static final int CROWD = 2_500;
    private static final int CLANS = 20;

    private final List<Player> players = new ArrayList<>(CROWD);
    private final List<EmbeddedChannel> channels = new ArrayList<>(CROWD);
    private Loop previous;
    private int next;
    private byte side = 1;

    /** The zone of a castle without the zones of the datapack. */
    private static final class CastleOfAField extends Castle {
        private ZoneNPoly field;

        private CastleOfAField() {
            super(0, null);
        }

        @Override
        public boolean checkIfInZone(int x, int y, int z) {
            return field.isInsideZone(x, y, z);
        }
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
        new InstanceManager();

        final Clan[] clans = new Clan[CLANS];
        for (int i = 0; i < CLANS; i++) {
            clans[i] = clan(i + 1);
        }
        bindSiege();
        set(TerritoryWarManager.class, null, "instance", bare(TerritoryWarManager.class));

        final SplittableRandom random = new SplittableRandom(42);
        final P267Adapter adapter = P267Benchmarks.replication();
        final AccessLevel user = bare(AccessLevel.class);
        final byte[] zones = new byte[ZoneId.getZoneCount()];
        zones[ZoneId.SIEGE.ordinal()] = 1;
        zones[ZoneId.PVP.ordinal()] = 1;
        for (int i = 0; i < CROWD; i++) {
            final Player player = bare(Player.class);
            final int clan = random.nextInt(CLANS);
            set(WorldObject.class, player, "objectId", 0x10000000 + i);
            set(
                    WorldObject.class,
                    player,
                    "location",
                    new Location(random.nextInt(-900, 900), random.nextInt(-900, 900), 0));
            set(Creature.class, player, "zones", zones);
            set(Player.class, player, "client", client(adapter));
            set(Player.class, player, "accessLevel", user);
            set(Player.class, player, "clientView", new ClientView(player));
            set(Player.class, player, "clan", clans[clan]);
            set(Player.class, player, "siegeState", (byte) (clan < CLANS / 2 ? 1 : 2));
            players.add(player);
        }
        for (Player viewer : players) {
            final Set<WorldObject> seen = get(ClientView.class, viewer.clientView(), "objects");
            seen.addAll(players);
            seen.remove(viewer);
        }
    }

    private static Clan clan(int id) {
        final Clan clan = bare(Clan.class);
        set(Clan.class, clan, "id", id);
        set(Clan.class, clan, "warList", new IntLinkedOpenHashSet());
        set(Clan.class, clan, "members", new Int2ObjectLinkedOpenHashMap<>());
        return clan;
    }

    // Half of the clans attack, the others defend.
    private static void bindSiege() {
        final Siege siege = bare(Siege.class);
        final Set<SiegeClan> attackers = new LinkedHashSet<>();
        final Set<SiegeClan> defenders = new LinkedHashSet<>();
        for (int i = 0; i < CLANS; i++) {
            final boolean attacks = i < CLANS / 2;
            (attacks ? attackers : defenders)
                    .add(new SiegeClan(i + 1, attacks ? SiegeClanType.ATTACKER : SiegeClanType.DEFENDER));
        }
        final CastleOfAField castle = bare(CastleOfAField.class);
        castle.field = field();
        set(Castle.class, castle, "siege", siege);
        set(Siege.class, siege, "castle", castle);
        set(Siege.class, siege, "attackerClans", attackers);
        set(Siege.class, siege, "defenderClans", defenders);
        set(Siege.class, siege, "normalSide", true);
        set(Siege.class, siege, "inProgress", true);
        final CastleManager castles = bare(CastleManager.class);
        set(CastleManager.class, castles, "castles", new ArrayList<>(List.of(castle)));
        set(CastleManager.class, null, "instance", castles);
        set(SiegeManager.class, null, "instance", bare(SiegeManager.class));
    }

    private static ZoneNPoly field() {
        final int corners = 16;
        final int[] x = new int[corners];
        final int[] y = new int[corners];
        for (int i = 0; i < corners; i++) {
            x[i] = (int) (2_000 * Math.cos(2 * Math.PI * i / corners));
            y[i] = (int) (2_000 * Math.sin(2 * Math.PI * i / corners));
        }
        return new ZoneNPoly(x, y, -1_000, 1_000);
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
        BenchmarkLoop.swap(previous);
    }

    /** One member of the siege tells the 2,499 others what it is to them now; the time is for one of them. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneTellsAll() {
        final Player shown = nextOnAnotherSide();
        for (Player viewer : players) {
            if (viewer != shown) {
                RelationUpdates.tell(shown, viewer);
            }
        }
    }

    /** One client is told what all 2,499 others are to it now; the time is for one of them. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneIsToldOfAll() {
        RelationUpdates.tellChanged(nextOnAnotherSide());
    }

    /** What of it is only the question. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public int oneAsksAll() {
        final Player shown = nextOnAnotherSide();
        int answers = 0;
        for (Player viewer : players) {
            if (viewer != shown) {
                answers += Relations.of(shown, viewer).bits() + (Hostility.attacksOnClick(viewer, shown) ? 1 : 0);
            }
        }
        return answers;
    }

    // 1,009 has no factor in common with 2,500, so the caches learn no order.
    private Player nextOnAnotherSide() {
        next = (next + 1_009) % CROWD;
        final Player shown = players.get(next);
        side = (byte) (3 - side);
        set(Player.class, shown, "siegeState", side);
        return shown;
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

    @SuppressWarnings("unchecked")
    private static <T> T get(Class<?> owner, Object target, String name) {
        try {
            final Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(target);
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
