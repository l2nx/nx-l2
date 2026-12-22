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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.HealthView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.PlayerActivityView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p267.GameXorKeys;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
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
 * A player appears before 2,500 others: its looks to all of them, without relation and shop sign.
 *
 * <p>What is shown are constants, so the stats and the bag a real player is asked for are left out: the frame of its own for each costs more than it
 * says here.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(value = 1, jvmArgs = "-Xmx3g")
@State(Scope.Thread)
public class NewcomerBenchmark {
    private static final int CROWD = 2_500;

    private final List<Player> viewers = new ArrayList<>(CROWD);
    private final List<EmbeddedChannel> channels = new ArrayList<>(CROWD);
    private Loop previous;
    private PlayerShown newcomer;

    private record Place(int x, int y, int z, int heading, Integer vehicle) implements PlaceView {}

    private record Health(boolean looksDead, double hpShare, double cpShare) implements HealthView {}

    private record Speed(
            double run,
            double walk,
            double swimRun,
            double swimWalk,
            double movementMultiplier,
            double attackMultiplier,
            int attackSpeed,
            int castSpeed,
            boolean running,
            boolean inWater,
            boolean flying)
            implements SpeedView {}

    private record Identity(
            Race race, Sex sex, PlayerClass playerClass, PlayerClass baseClass, int level, boolean gameMaster)
            implements IdentityView {}

    private record Looks(
            String name,
            String title,
            int nameColor,
            int titleColor,
            int hairStyle,
            int hairColor,
            int face,
            double collisionRadius,
            double collisionHeight,
            Integer transformationId,
            MountType mountType,
            Integer mountNpcId,
            Integer agathionId,
            int[] cubicIds,
            int visualEffects,
            int specialVisualEffects,
            int eventVisualEffects,
            Team team)
            implements LooksView {}

    private record Equipment(int enchantEffect, int talismanSlots, boolean cloakSlot, boolean weaponEquipped)
            implements EquipmentView {
        @Override
        public boolean isWorn(int slot) {
            return true;
        }

        @Override
        public int itemHandle(int slot) {
            return 1_000 + slot;
        }

        @Override
        public int itemId(int slot) {
            return 10_000 + slot;
        }

        @Override
        public Integer augmentation(int slot) {
            return null;
        }
    }

    private record Standing(
            int pvpFlag,
            int karma,
            boolean noblesse,
            boolean hero,
            int recommendations,
            Integer cursedWeaponLevel,
            SiegeSide siegeSide)
            implements StandingView {}

    private record Membership(
            Integer clanId,
            Integer crestId,
            Integer largeCrestId,
            Integer allianceId,
            Integer allianceCrestId,
            boolean leader,
            int reputation,
            int pledgeClass,
            int pledgeType)
            implements ClanView {}

    private record Activity(
            boolean inCombat, boolean seated, PrivateStoreType privateStore, boolean seeksParty, Location bait)
            implements PlayerActivityView {}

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
        final P267Adapter adapter = P267Benchmarks.replication();
        for (int i = 0; i < CROWD; i++) {
            final Player viewer = bare(Player.class);
            set(Player.class, viewer, "client", client(adapter));
            viewers.add(viewer);
        }
        newcomer = PlayerShown.builder()
                .handle(0x10000001)
                .place(new Place(1, 2, 3, 4, null))
                .health(new Health(false, 1, 1))
                .speed(new Speed(120, 60, 50, 50, 1.2, 1.1, 400, 333, true, false, false))
                .identity(new Identity(Race.HUMAN, Sex.MALE, PlayerClass.FIGHTER, PlayerClass.FIGHTER, 80, false))
                .looks(new Looks(
                        "NewcomerName",
                        "Of the crowd",
                        1,
                        2,
                        1,
                        1,
                        1,
                        9,
                        23,
                        null,
                        MountType.NONE,
                        null,
                        null,
                        new int[0],
                        0,
                        0,
                        0,
                        Team.NONE))
                .equipment(new Equipment(16, 6, true, true))
                .standing(new Standing(0, 0, true, false, 10, null, null))
                .clan(new Membership(1, 2, 3, 4, 5, false, 1_000, 5, 0))
                .activity(new Activity(false, false, PrivateStoreType.NONE, false, null))
                .build();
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

    @Benchmark
    public void oneFrameForAll() {
        Replication.tell(viewers, newcomer);
    }

    /** As it was: each viewer is told by itself. */
    @Benchmark
    public void aFrameForEach() {
        for (Player viewer : viewers) {
            viewer.tell(newcomer);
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
