/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.world.combat.CreatureDied;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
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
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import sun.reflect.ReflectionFactory;

/** What the publication of a death costs when neither of its two listeners has anything to do, as for nearly every death. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(3)
@State(Scope.Thread)
public class DomainEventBenchmark {
    public enum Dead {
        MONSTER,
        /** In no arena and no party. */
        PLAYER
    }

    @Param
    private Dead dead;

    private Loop previous;
    private AnnotationConfigApplicationContext context;
    private Creature creature;
    private Player killer;

    @Setup
    public void setUp() throws ReflectiveOperationException {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-10-26T12:00:00Z"), ZoneOffset.UTC);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);

        context = new AnnotationConfigApplicationContext();
        context.registerBean(SimpleMeterRegistry.class);
        context.register(
                DomainEventMulticaster.class,
                DomainEvents.class,
                KrateiCube.class,
                UndergroundColiseum.class,
                Angling.class);
        context.refresh();

        creature = dead == Dead.PLAYER ? allocate(Player.class) : allocate(Monster.class);
        killer = allocate(Player.class);
    }

    @TearDown
    public void tearDown() {
        context.close();
        WorldPartition.swap(previous);
    }

    @Benchmark
    public void publish() {
        DomainEvents.publish(new CreatureDied(creature, killer));
    }

    /** The constructors need the static data and a database. */
    @SuppressWarnings("unchecked")
    private static <T> T allocate(Class<T> type) throws ReflectiveOperationException {
        return (T) ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                .newInstance();
    }
}
