/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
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
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** The pass of the world in which a command channel is dissolved, without the work of the network threads. */
@BenchmarkMode({Mode.AverageTime, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 3)
@Measurement(iterations = 5, time = 5)
@State(Scope.Thread)
public class CommandChannelBenchmark {
    private static final int MEMBERS = 9;

    @Param({"10", "50", "250"})
    private int parties;

    private final List<Party> joined = new ArrayList<>();
    private CrowdConnections connections;
    private Loop previous;
    private CommandChannel channel;

    @Setup
    public void setUp() {
        final Loop loop = new Loop(
                PartitionRuntime.WORLD,
                new ManualGameClock(Instant.parse("2026-12-23T12:00:00Z"), ZoneOffset.UTC),
                1L,
                EngineProperties.defaults(),
                new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, 8);
        for (int i = 0; i < parties; i++) {
            joined.add(party(i));
        }
    }

    private Party party(int number) {
        final Party party = Bare.of(Party.class);
        final ObjectArrayList<Player> members = new ObjectArrayList<>();
        for (int i = 0; i < MEMBERS; i++) {
            final Player player = Bare.of(Player.class);
            Bare.set(WorldObject.class, player, "objectId", (number * MEMBERS) + i + 1);
            Bare.set(WorldObject.class, player, "name", "MemberOfTheParty");
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
            Bare.set(Player.class, player, "party", party);
            members.add(player);
        }
        Bare.set(Party.class, party, "members", members);
        return party;
    }

    @Setup(Level.Invocation)
    public void form() {
        channel = new CommandChannel(joined.getFirst().getLeader());
        joined.subList(1, parties).forEach(channel::addParty);
        connections.drain();
    }

    @Benchmark
    public void dissolve() {
        BenchmarkLoop.runInPass(channel::disbandChannel);
    }

    @TearDown(Level.Invocation)
    public void write() {
        final int reached = connections.drain();
        if (reached != parties * MEMBERS) {
            throw new IllegalStateException(reached + " of " + (parties * MEMBERS) + " learnt of it");
        }
    }

    @TearDown
    public void tearDown() {
        connections.close();
        BenchmarkLoop.swap(previous);
    }
}
