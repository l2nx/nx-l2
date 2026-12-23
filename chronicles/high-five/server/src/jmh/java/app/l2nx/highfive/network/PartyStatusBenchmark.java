/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static net.bytebuddy.matcher.ElementMatchers.named;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p267.mapper.SharedMapper;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.OutboundMapper;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.party.PartyWindows;
import app.l2nx.highfive.party.view.PartyMemberChanged;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p267.GameXorKeys;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowUpdate;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.dynamic.scaffold.subclass.ConstructorStrategy;
import net.bytebuddy.implementation.FixedValue;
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
import sun.reflect.ReflectionFactory;

/** A fight in one pass: the bars of all nine members have moved, and each of the other eight is told, down to the bytes. */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
public class PartyStatusBenchmark {
    private static final int MEMBERS = 9;
    /** Length, opcode, handle, a name of 16 characters and eight numbers. */
    private static final int FRAME_BYTES = 2 + 1 + 4 + (17 * 2) + (8 * 4);
    /** Length, opcode, handle, flags, six bars, level, class and vitality. */
    private static final int LATER_FRAME_BYTES = 2 + 1 + 4 + 2 + (6 * 4) + 1 + 2 + 4;

    /** How many of the nine play the client of protocol 557. */
    @Param({"0", "4"})
    int laterClients;

    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private final List<ClientPort> ports = new ArrayList<>();
    private final List<Player> members = new ArrayList<>();
    private Loop previous;

    @Setup
    public void setUp() throws ReflectiveOperationException {
        final P267Adapter adapter = new P267Adapter(new P267Mappers(List.of(new ChangedMapper())));
        final P557Adapter later = new P557Adapter(new P557Mappers(List.of(new LaterChangedMapper())));
        final Loop loop = new Loop(
                PartitionRuntime.WORLD,
                new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC),
                1L,
                EngineProperties.defaults(),
                new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        final Player member = member();
        Vitality.startWith(member, Vitality.MAX_POINTS);
        for (int i = 0; i < MEMBERS; i++) {
            members.add(member);
            if (i < laterClients) {
                connect(later, 557);
            } else {
                connect(adapter, 267);
            }
        }
        for (int i = 0; i < MEMBERS; i++) {
            tellTheOthers(i);
        }
        for (int i = 0; i < MEMBERS; i++) {
            final EmbeddedChannel channel = channels.get(i);
            channel.runPendingTasks();
            // The queue writes the frames of one flush as one buffer.
            final int written = channel.outboundMessages().stream()
                    .mapToInt(message -> ((ByteBuf) message).readableBytes())
                    .sum();
            if (written != (MEMBERS - 1) * (i < laterClients ? LATER_FRAME_BYTES : FRAME_BYTES)) {
                throw new IllegalStateException("A member got " + written + " bytes");
            }
            channel.releaseOutbound();
        }
    }

    /**
     * A player that answers with constants. A mock costs seven times what is measured here, and the class has no
     * constructor for others.
     */
    private static Player member() throws ReflectiveOperationException {
        final Class<? extends Player> type = new ByteBuddy()
                .subclass(Player.class, ConstructorStrategy.Default.NO_CONSTRUCTORS)
                .method(named("getObjectId"))
                .intercept(FixedValue.value(0x10000001))
                .method(named("getName"))
                .intercept(FixedValue.value("MemberOfTheParty"))
                .method(named("getCurrentCp"))
                .intercept(FixedValue.value(4_000.0))
                .method(named("getMaxCp"))
                .intercept(FixedValue.value(5_000))
                .method(named("getCurrentHp"))
                .intercept(FixedValue.value(9_000.0))
                .method(named("getMaxHp"))
                .intercept(FixedValue.value(12_000))
                .method(named("getCurrentMp"))
                .intercept(FixedValue.value(3_000.0))
                .method(named("getMaxMp"))
                .intercept(FixedValue.value(4_500))
                .method(named("getLevel"))
                .intercept(FixedValue.value(85))
                .method(named("getPlayerClass"))
                .intercept(FixedValue.reference(PlayerClass.getPlayerClass(88)))
                .make()
                .load(Player.class.getClassLoader())
                .getLoaded();
        return type.cast(ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                .newInstance());
    }

    private void connect(GameProtocolAdapter adapter, int version) {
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
        connection.bind(null, new GameClient(connection) {
            @Override
            public SessionState getConnectionState() {
                return SessionState.AUTHED;
            }
        });
        connection.accept(adapter, version);
        connection.outbound().send(adapter.keyFrame(channel.alloc(), key));
        channel.runPendingTasks();
        channel.releaseOutbound();
        channels.add(channel);
        ports.add(new GameClientAdapter(connection));
    }

    @TearDown
    public void tearDown() {
        BenchmarkLoop.swap(previous);
        for (EmbeddedChannel channel : channels) {
            channel.finishAndReleaseAll();
        }
    }

    @Benchmark
    public void allMembersChanged() {
        for (int i = 0; i < MEMBERS; i++) {
            tellTheOthers(i);
        }
        for (EmbeddedChannel channel : channels) {
            channel.runPendingTasks();
            channel.releaseOutbound();
        }
    }

    private void tellTheOthers(int changed) {
        Audience.emit(PartyWindows.changed(members.get(changed)), send -> {
            for (int i = 0; i < MEMBERS; i++) {
                if (i != changed) {
                    send.accept(ports.get(i));
                }
            }
        });
    }

    private static final class ChangedMapper implements SharedMapper<PartyMemberChanged> {
        @Override
        public Class<PartyMemberChanged> eventType() {
            return PartyMemberChanged.class;
        }

        @Override
        public Object map(PartyMemberChanged event) {
            return new PartySmallWindowUpdate(event);
        }
    }

    // The rows of the real table are not public.
    private static final class LaterChangedMapper implements OutboundMapper<PartyMemberChanged> {
        @Override
        public Class<PartyMemberChanged> eventType() {
            return PartyMemberChanged.class;
        }

        @Override
        public Object map(PartyMemberChanged event) {
            final VitalsView vitals = event.vitals();
            return SPartySmallWindowUpdate.builder()
                    .objectId(event.handle())
                    .cp((int) vitals.cp())
                    .maxCp(vitals.maxCp())
                    .hp((int) vitals.hp())
                    .maxHp(vitals.maxHp())
                    .mp((int) vitals.mp())
                    .maxMp(vitals.maxMp())
                    .level(event.level())
                    .classId(event.classId())
                    .vitality(event.vitalityPoints())
                    .build();
        }
    }
}
