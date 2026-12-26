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
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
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
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * The start of a siege with 2,500 players in one place, for one of them: times 2,500 it is the whole.
 *
 * <p>The players and the castle are real objects without their constructor, each viewer has a real connection. The event loops write outside the measured time.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@State(Scope.Thread)
public class RelationBenchmark {
    private static final int CROWD = 2_500;
    private static final int CLANS = 20;
    private static final int CASTLE = 1;

    @Param({"8", "64"})
    private int eventLoops;

    private final List<Player> players = new ArrayList<>(CROWD);
    private CrowdConnections connections;
    private Loop previous;
    private int next;
    private final Clan[] clans = new Clan[CLANS];
    private boolean attacks = true;
    private Player arrived;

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
        new InstanceManager(null);

        for (int i = 0; i < CLANS; i++) {
            clans[i] = clan(i + 1);
        }
        bindSiege();
        Bare.set(TerritoryWarManager.class, null, "instance", Bare.of(TerritoryWarManager.class));

        final SplittableRandom random = new SplittableRandom(42);
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, eventLoops);
        final AccessLevel user = Bare.of(AccessLevel.class);
        final byte[] zones = new byte[ZoneId.getZoneCount()];
        zones[ZoneId.SIEGE.ordinal()] = 1;
        zones[ZoneId.PVP.ordinal()] = 1;
        for (int i = 0; i < CROWD; i++) {
            final Player player = Bare.of(Player.class);
            final int clan = random.nextInt(CLANS);
            Bare.set(WorldObject.class, player, "objectId", 0x10000000 + i);
            Bare.set(
                    WorldObject.class,
                    player,
                    "location",
                    new Location(random.nextInt(-900, 900), random.nextInt(-900, 900), 0));
            Bare.set(Creature.class, player, "zones", zones);
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
            Bare.set(Player.class, player, "accessLevel", user);
            Bare.set(Player.class, player, "clientView", new ClientView(player, 0x10000000 + i));
            Bare.set(Player.class, player, "clan", clans[clan]);
            // Who enters a siege is asked its level for the fame: at the first one it gains none.
            player.initCharStat();
            SiegeSides.entered(player, CASTLE);
            players.add(player);
        }
        Bare.meet(players);
    }

    private static Clan clan(int id) {
        final Clan clan = Bare.of(Clan.class);
        Bare.set(Clan.class, clan, "id", id);
        Bare.set(Clan.class, clan, "warList", new IntLinkedOpenHashSet());
        Bare.set(Clan.class, clan, "members", new Int2ObjectLinkedOpenHashMap<>());
        return clan;
    }

    // Half of the clans attack, the others defend.
    private static void bindSiege() {
        final Siege siege = Bare.of(Siege.class);
        final Int2ObjectMap<SiegeClan> attackers = new Int2ObjectLinkedOpenHashMap<>();
        final Int2ObjectMap<SiegeClan> defenders = new Int2ObjectLinkedOpenHashMap<>();
        for (int i = 0; i < CLANS; i++) {
            final boolean attacks = i < CLANS / 2;
            (attacks ? attackers : defenders)
                    .put(i + 1, new SiegeClan(i + 1, attacks ? SiegeClanType.ATTACKER : SiegeClanType.DEFENDER));
        }
        final CastleOfAField castle = Bare.of(CastleOfAField.class);
        castle.field = field();
        Bare.set(Castle.class, castle, "siege", siege);
        Bare.set(Siege.class, siege, "castle", castle);
        Bare.set(Siege.class, siege, "attackers", attackers);
        Bare.set(Siege.class, siege, "defenders", defenders);
        Bare.set(Siege.class, siege, "inProgress", true);
        SiegeSides.begun(CASTLE, siege);
        final CastleManager castles = Bare.of(CastleManager.class);
        Bare.set(CastleManager.class, castles, "castles", new ArrayList<>(List.of(castle)));
        Bare.set(CastleManager.class, null, "instance", castles);
        Bare.set(SiegeManager.class, null, "instance", Bare.of(SiegeManager.class));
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

    @TearDown(Level.Invocation)
    public void write() {
        connections.drain();
        if (arrived != null) {
            Bare.meetAgain(arrived, players);
            arrived = null;
        }
    }

    @TearDown
    public void tearDown() {
        connections.close();
        BenchmarkLoop.swap(previous);
    }

    /** One member of the siege tells the 2,499 others what it is to them now; the time is for one of them. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneTellsAll() {
        final Player shown = nextOnAnotherSide();
        BenchmarkLoop.runInPass(() -> {
            for (Player viewer : players) {
                if (viewer != shown) {
                    RelationUpdates.tell(shown, viewer);
                }
            }
        });
    }

    /** One client is told what all 2,499 others are to it now; the time is for one of them. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneIsToldOfAll() {
        final Player viewer = nextOnAnotherSide();
        BenchmarkLoop.runInPass(() -> RelationUpdates.tellChanged(viewer));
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

    /**
     * One comes walking into the crowd, as {@code ClientView.send} shows it: its look, what it is to each and where it goes. The look is a constant,
     * and it has no shop. The time is for one of those who see it.
     */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneArrives() {
        final Player shown = nextOnAnotherSide();
        arrived = shown;
        final PlayerShown look = NewcomerBenchmark.look(shown.getObjectId());
        BenchmarkLoop.runInPass(() -> {
            final List<Player> seeing = seeing(shown);
            Replication.tell(shown, seeing, look);
            RelationUpdates.tellIfChanged(shown, seeing);
            Replication.tell(shown, seeing, walk(shown));
        });
    }

    /** What of it is the relation. */
    @Benchmark
    @OperationsPerInvocation(CROWD - 1)
    public void oneArrivesRelationOnly() {
        final Player shown = nextOnAnotherSide();
        arrived = shown;
        BenchmarkLoop.runInPass(() -> RelationUpdates.tellIfChanged(shown, seeing(shown)));
    }

    private List<Player> seeing(Player shown) {
        final List<Player> seeing = new ArrayList<>(players);
        seeing.removeIf(viewer -> !viewer.clientView().contains(shown));
        return seeing;
    }

    private static MovementStarted walk(Player shown) {
        return MovementStarted.builder()
                .handle(shown.getObjectId())
                .place(new ObjectPlace(shown))
                .destination(Destination.Point.builder().x(1).y(2).z(3).build())
                .build();
    }

    // 1,009 has no factor in common with 2,500, so the caches learn no order.
    private Player nextOnAnotherSide() {
        next = (next + 1_009) % CROWD;
        final Player shown = players.get(next);
        attacks = !attacks;
        Bare.set(Player.class, shown, "clan", clans[attacks ? 0 : CLANS / 2]);
        return shown;
    }
}
