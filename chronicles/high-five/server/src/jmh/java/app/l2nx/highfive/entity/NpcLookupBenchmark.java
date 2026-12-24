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
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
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
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** One NPC is looked for among 100,000 of 5,000 templates, and one comes and goes. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@State(Scope.Thread)
public class NpcLookupBenchmark {
    private static final int OBJECTS = 100_000;
    private static final int TEMPLATES = 5_000;
    private static final int ABSENT = -1;

    @Param({"4321", "" + ABSENT})
    private int sought;

    private final List<Npc> npcs = new ArrayList<>(OBJECTS);
    private Loop previous;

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
        final List<NpcTemplate> templates = new ArrayList<>(TEMPLATES);
        for (int id = 0; id < TEMPLATES; id++) {
            final NpcTemplate template = Bare.of(NpcTemplate.class);
            Bare.set(NpcTemplate.class, template, "id", id);
            templates.add(template);
        }
        for (int handle = 1; handle <= OBJECTS; handle++) {
            final Npc npc = Bare.of(Npc.class);
            Bare.set(WorldObject.class, npc, "objectId", handle);
            Bare.set(Creature.class, npc, "template", templates.get(handle % TEMPLATES));
            npcs.add(npc);
            World.addObject(npc);
        }
    }

    @TearDown
    public void tearDown() {
        npcs.forEach(World::removeObject);
        BenchmarkLoop.swap(previous);
    }

    @Benchmark
    public Npc find() {
        return World.getNpc(sought);
    }

    /** What an entry into the world and a way out of it cost with the index kept. */
    @Benchmark
    public void leaveAndEnter() {
        final Npc npc = npcs.get(OBJECTS / 2);
        World.removeObject(npc);
        World.addObject(npc);
    }
}
