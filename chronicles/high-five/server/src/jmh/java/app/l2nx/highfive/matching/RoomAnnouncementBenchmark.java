/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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

/**
 * One portion of the announcement of a party room on the world loop: who gets it, the packet, and its way to the queues of
 * the connections. The work of the event loops is left out.
 */
@BenchmarkMode({Mode.AverageTime, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 2,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 3)
@State(Scope.Thread)
public class RoomAnnouncementBenchmark {
    private final List<Player> portion = new ArrayList<>();
    private CrowdConnections connections;
    private Loop previous;
    private PartyRoomAnnounced event;

    @Setup
    public void setUp() {
        final Loop loop = new Loop(
                PartitionRuntime.WORLD,
                new ManualGameClock(Instant.parse("2026-12-24T12:00:00Z"), ZoneOffset.UTC),
                1L,
                EngineProperties.defaults(),
                new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        connections = new CrowdConnections(P267Benchmarks.announcements(), 267, 8);
        for (int i = 1; i <= RoomAnnouncements.PORTION; i++) {
            final Player player = Bare.of(Player.class);
            Bare.set(WorldObject.class, player, "objectId", i);
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
            Bare.set(Player.class, player, "online", true);
            BlockLists.restore(player, List.of(1_000_001, 1_000_002, 1_000_003));
            portion.add(player);
        }
        event = new PartyRoomAnnounced(
                1,
                "Player1",
                RoomShown.builder()
                        .id(1)
                        .title("Hunters")
                        .minLevel(40)
                        .maxLevel(60)
                        .maxMembers(9)
                        .build(),
                3);
    }

    @Benchmark
    public void portion() {
        BenchmarkLoop.runInPass(() -> RoomAnnouncements.tell(portion, portion.getFirst(), event));
    }

    @TearDown(Level.Invocation)
    public void write() {
        final int reached = connections.drain();
        if (reached != RoomAnnouncements.PORTION) {
            throw new IllegalStateException(reached + " of " + RoomAnnouncements.PORTION + " got it");
        }
    }

    @TearDown
    public void tearDown() {
        connections.close();
        BenchmarkLoop.swap(previous);
    }
}
