/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Puts a loop with a clock and a seed of its own in the place of the loop of a booted server while a scene plays, so the
 * scene repeats itself. Only inside a task of the server's loop, which waits meanwhile; nothing is saved.
 */
public final class SceneLoop {
    // One for all scenes: it makes a TransactionTemplate, and that asks for its logger each time, on the loop the
    // scenes run on.
    private static final AggregateWriter WITHOUT_A_DATABASE = new AggregateWriter(
            mock(JdbcTemplate.class, withSettings().stubOnly()),
            mock(PlatformTransactionManager.class, withSettings().stubOnly()),
            Runnable::run,
            new SimpleMeterRegistry());

    private SceneLoop() {}

    /** How much one pass may do. The budgets are real time, whatever clock the scene has. */
    public enum Budgets {
        /**
         * For a record: a slow machine would spend them and put due timers and sends off to the next pass. A pass does all
         * there is, so its length says nothing about a server.
         */
        ENDLESS {
            @Override
            public LongSupplier nanoClock() {
                return () -> 0;
            }

            @Override
            EngineProperties settings() {
                return EngineProperties.defaults().toBuilder()
                        .deadlineBudget(Duration.ofDays(1))
                        .inputBudget(Duration.ofDays(1))
                        .passBudget(Duration.ofDays(1))
                        .build();
            }
        },
        /** For a measurement: work goes in portions, as when people play. */
        OF_THE_SERVER {
            @Override
            public LongSupplier nanoClock() {
                return System::nanoTime;
            }

            @Override
            EngineProperties settings() {
                return EngineProperties.defaults();
            }
        };

        /** For whatever has a budget of its own. */
        public abstract LongSupplier nanoClock();

        abstract EngineProperties settings();
    }

    /** For a scene that is about something the game warns of, or that builds what the datapack never has. */
    public static void expectWarning(String start) {
        WarnedInTheScene.expect(start);
    }

    /** @param scene drives the passes itself */
    public static void run(GameClock clock, long seed, Budgets budgets, Consumer<Loop> scene) {
        final Object ofTheServer = bound();
        final List<Aggregate> aggregates = WorldPartition.writeBehind().aggregates();
        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final Loop loop = new Loop(PartitionRuntime.WORLD, clock, seed, budgets.settings(), registry);
        WorldPartition.bind(loop);
        final MassWork workOfTheServer = MassWork.swap(new MassWork(budgets.nanoClock()));
        try (WarnedInTheScene warned = new WarnedInTheScene()) {
            loop.execute(() -> installWriteBehind(loop, aggregates));
            scene.accept(loop);
            warned.requireOnlyWhatWasExpected();
            // The loop logs what a timer throws and goes on.
            final double failures = registry.get("l2nx.engine.failures").counters().stream()
                    .mapToDouble(Counter::count)
                    .sum();
            if (failures > 0) {
                throw new IllegalStateException("Work of the scene failed, see the log: " + failures);
            }
        } finally {
            MassWork.swap(workOfTheServer);
            bind(ofTheServer);
        }
    }

    /** One the server has, for a script that saves it by its id. */
    private record WithoutRows(UUID id, String type) implements Aggregate {
        @Override
        public List<AggregatePart<?, ?>> parts() {
            return List.of();
        }
    }

    private static void installWriteBehind(Loop loop, List<Aggregate> aggregates) {
        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        WorldPartition.install(new WriteBehind(
                WITHOUT_A_DATABASE,
                WorldPartition.inFlightAggregates(),
                loop,
                Duration.ofDays(365_000),
                Duration.ofDays(1),
                registry));
        aggregates.forEach(
                aggregate -> WorldPartition.writeBehind().register(new WithoutRows(aggregate.id(), aggregate.type())));
    }

    // Swapping the loop alone would lose what the server keeps beside it: its write-behind and its loaded characters.
    private static Object bound() {
        try {
            return field().get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void bind(Object bound) {
        try {
            field().set(null, bound);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field() {
        try {
            final Field field = WorldPartition.class.getDeclaredField("world");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }
}
