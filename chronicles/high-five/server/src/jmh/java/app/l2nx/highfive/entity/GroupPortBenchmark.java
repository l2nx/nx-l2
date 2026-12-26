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
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import app.l2nx.highfive.replication.view.Despawned;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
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
import org.openjdk.jmh.infra.Blackhole;

/** Who a broadcast goes to, in a crowd of 2,500 whose viewers change between two of them. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@State(Scope.Thread)
public class GroupPortBenchmark {
    private static final int CROWD = 2_500;
    private static final int BROADCASTS = 100;

    @Param({"8", "64"})
    private int eventLoops;

    private record Viewer(Player player, Lane lane) {}

    private final List<Viewer> all = new ArrayList<>();
    private final Viewers viewers = new Viewers();
    private CrowdConnections connections;
    private int next;
    private Loop previous;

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
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, eventLoops);
        final Player shown = Bare.of(Player.class);
        shown.setSpawned(true);
        for (int i = 0; i < CROWD; i++) {
            final Player player = Bare.of(Player.class);
            player.setSpawned(true);
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
            Bare.set(Player.class, player, "clientView", new ClientView(player, i));
            // A list of viewers reads the number of each view, and a view takes one with its first object.
            player.clientView().take(shown);
            final Viewer viewer = new Viewer(player, GameClientGroup.laneOf(player.getPort()));
            all.add(viewer);
            viewers.add(viewer.player(), viewer.lane());
        }
        viewers.forEachPort(_ -> {});
        changeAndSend();
        if (connections.drain() != CROWD) {
            throw new IllegalStateException("Not everybody was reached");
        }
    }

    /** One goes and comes back between two broadcasts, for one of them. */
    @Benchmark
    @OperationsPerInvocation(BROADCASTS)
    public void changeAndSend() {
        BenchmarkLoop.runInPass(() -> {
            for (int i = 0; i < BROADCASTS; i++) {
                next = (next + 1_009) % CROWD;
                final Viewer viewer = all.get(next);
                viewers.remove(viewer.player(), viewer.lane());
                viewers.add(viewer.player(), viewer.lane());
                Audience.emit(new Despawned(1), viewers::forEachPort);
            }
        });
    }

    @TearDown(Level.Invocation)
    public void write() {
        connections.drain();
    }

    /** The first broadcast of somebody who has just come into the crowd. */
    @Benchmark
    public void firstAsk(Blackhole into) {
        final Viewers fresh = new Viewers();
        for (Viewer viewer : all) {
            fresh.add(viewer.player(), viewer.lane());
        }
        final Consumer<ClientPort> take = into::consume;
        fresh.forEachPort(take);
    }

    @TearDown
    public void tearDown() {
        connections.close();
        BenchmarkLoop.swap(previous);
    }
}
