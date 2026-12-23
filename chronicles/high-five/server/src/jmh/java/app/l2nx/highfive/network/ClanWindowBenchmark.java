/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static net.bytebuddy.matcher.ElementMatchers.named;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.StoredClan;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p267.mapper.SharedMapper;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceiveSubPledgeCreated;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowInfoUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDeleteAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p267.GameXorKeys;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.description.modifier.Visibility;
import net.bytebuddy.dynamic.scaffold.subclass.ConstructorStrategy;
import net.bytebuddy.implementation.FieldAccessor;
import net.bytebuddy.implementation.FixedValue;
import net.bytebuddy.implementation.StubMethod;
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
 * A clan of 220 members who are all in the game: how long the world loop is busy with the changes of one pass. The write
 * to the sockets is not measured, nor the state of each player, which the replication sends in portions.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
public class ClanWindowBenchmark {
    private static final int CLAN_ID = 1;
    private static final int MEMBERS = 220;
    private static final int MAIN_UNIT = 40;
    private static final int CHANGES = 100;
    private static final int FIRST_ID = 268_480_000;

    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private Loop loop;
    private Loop previous;
    private MassWork previousWork;
    private Clan clan;

    // Setup runs on the benchmark thread, which therefore owns the world loop.
    @Setup
    public void setUp() throws ReflectiveOperationException {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC);
        loop = new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        // A clock that stands still: nothing waits for its turn, all of it is measured.
        previousWork = MassWork.swap(new MassWork(() -> 0));
        BenchmarkLoop.installWriteBehind(loop);
        ClockBridge.bindLoops(clock);
        final IdentityRegistry registry =
                new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        new IdManager(registry);
        final List<CharacterClanMember> rows = new ArrayList<>();
        for (int i = 0; i < MEMBERS; i++) {
            rows.add(CharacterClanMember.builder()
                    .objectId(FIRST_ID + i)
                    .name("member" + i)
                    .level(40)
                    .pledgeType(i < MAIN_UNIT ? 0 : 100)
                    .powerGrade(6)
                    .sex(Sex.MALE)
                    .race(Race.HUMAN)
                    .build());
        }
        // The warehouse of the clan is empty.
        final ItemRepository noItems = new ItemRepository(null, null, registry, null, null) {
            @Override
            public List<ItemEntity> findOwned(UUID ownerId, Collection<ItemLocation> locations) {
                return List.of();
            }
        };
        new ItemManager(noItems, registry, null, null);
        clan = new Clan(
                CLAN_ID,
                StoredClan.builder()
                        .row(ClanRow.builder()
                                .id(registry.assignId(CLAN_ID))
                                .name("Bench")
                                .reputationScore(1_000)
                                .leaderCharacterId(registry.assignId(FIRST_ID))
                                .build())
                        .privileges(List.of())
                        .subPledges(List.of())
                        .skills(List.of())
                        .wars(List.of())
                        .members(rows)
                        .build());
        final GameProtocolAdapter adapter = new P267Adapter(new P267Mappers(List.of(
                new Row<>(ClanChanged.class, event -> new PledgeShowInfoUpdate(event.clan())),
                new Row<>(ClanClosed.class, _ -> PledgeShowMemberListDeleteAll.STATIC_PACKET),
                new Row<>(ClanShown.class, ClanWindowBenchmark::window))));
        final Class<? extends Player> type = memberType();
        for (int i = 0; i < MEMBERS; i++) {
            final Player player = type.cast(ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                    .newInstance());
            type.getField("handle").set(player, FIRST_ID + i);
            set(Player.class, player, "client", connect(adapter, 267));
            set(ClanMember.class, clan.getClanMember(FIRST_ID + i), "player", player);
        }
    }

    private static void set(Class<?> type, Object target, String name, Object value)
            throws ReflectiveOperationException {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    /** A player that answers with constants: a mock would cost more than what is measured. */
    private static Class<? extends Player> memberType() {
        return new ByteBuddy()
                .subclass(Player.class, ConstructorStrategy.Default.NO_CONSTRUCTORS)
                .defineField("handle", int.class, Visibility.PUBLIC)
                .method(named("getObjectId"))
                .intercept(FieldAccessor.ofField("handle"))
                .method(named("getName"))
                .intercept(FixedValue.value("MemberOfTheClan"))
                .method(named("getLevel"))
                .intercept(FixedValue.value(85))
                .method(named("getPlayerClass"))
                .intercept(FixedValue.reference(PlayerClass.getPlayerClass(88)))
                .method(named("getRace"))
                .intercept(FixedValue.value(Race.HUMAN))
                .method(named("getAppearance"))
                .intercept(FixedValue.reference(new PlayerAppearance((byte) 0, (byte) 0, (byte) 0, false)))
                .method(named("isOnline"))
                .intercept(FixedValue.value(true))
                .method(named("isInOfflineMode"))
                .intercept(FixedValue.value(false))
                .method(named("updateUserInfo"))
                .intercept(StubMethod.INSTANCE)
                .make()
                .load(Player.class.getClassLoader())
                .getLoaded();
    }

    private GameClient connect(GameProtocolAdapter adapter, int version) {
        final byte[] key = GameXorKeys.random();
        final GameFrameCipher cipher = GameFrameCipher.server();
        cipher.setKey(key);
        final NetworkMetrics metrics = NetworkMetrics.noop();
        final NetworkProperties properties = NetworkProperties.defaults().toBuilder()
                .flushInterval(Duration.ofNanos(1))
                .build();
        final OutboundQueue outbound = new OutboundQueue(cipher, properties, metrics);
        final EmbeddedChannel channel = TestChannels.embedded(outbound);
        channel.unfreezeTime();
        final GameConnection connection =
                new GameConnection(channel, cipher, outbound, metrics, NetworkProperties.defaults());
        channel.attr(GameConnection.KEY).set(connection);
        // An old packet asks its receiver for the state of a session, which there is none of here.
        final ClientPort port = new GameClientAdapter(connection);
        final GameClient client = new GameClient(connection) {
            @Override
            public SessionState getConnectionState() {
                return SessionState.AUTHED;
            }

            @Override
            public ClientPort port() {
                return port;
            }
        };
        connection.bind(null, client);
        connection.accept(adapter, version);
        connection.outbound().send(adapter.keyFrame(channel.alloc(), key));
        channel.runPendingTasks();
        channel.releaseOutbound();
        channels.add(channel);
        return client;
    }

    @TearDown
    public void tearDown() {
        MassWork.swap(previousWork);
        BenchmarkLoop.swap(previous);
        channels.forEach(EmbeddedChannel::finishAndReleaseAll);
    }

    @Benchmark
    public void hundredChanges() {
        for (int i = 0; i < CHANGES; i++) {
            clan.addReputationScore(1);
        }
        endPass();
    }

    @Benchmark
    public void wholeWindow() {
        clan.broadcastClanStatus();
        endPass();
    }

    private void endPass() {
        loop.runPass(loop.getPassTime());
    }

    // The network threads write in the server, not the loop.
    @TearDown(Level.Invocation)
    public void write() {
        int bytes = 0;
        for (EmbeddedChannel channel : channels) {
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                bytes += ((ByteBuf) message).readableBytes();
            }
            channel.releaseOutbound();
        }
        if (bytes == 0) {
            throw new IllegalStateException("The members got nothing");
        }
    }

    // The rows of the real table are not public.
    private static List<ServerPacket> window(ClanShown event) {
        final List<ServerPacket> packets = new ArrayList<>();
        packets.add(new PledgeShowMemberListAll(
                event.clan(),
                event.members().stream().filter(member -> member.subunit() == 0).toList()));
        event.subunits().stream().map(PledgeReceiveSubPledgeCreated::new).forEach(packets::add);
        event.members().stream()
                .filter(member -> member.subunit() != 0)
                .map(PledgeShowMemberListAdd::new)
                .forEach(packets::add);
        return packets;
    }

    private record Row<E extends ViewEvent>(Class<E> eventType, Function<E, Object> packet) implements SharedMapper<E> {
        @Override
        public Object map(E event) {
            return packet.apply(event);
        }
    }
}
