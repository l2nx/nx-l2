/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.network.StateViews;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import lombok.Builder;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.platform.commons.support.AnnotationSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.util.unit.DataSize;

/**
 * Users declare {@code @Execution(SAME_THREAD)} and {@code @ResourceLock(LOCK)}: the bridges to the loop and to the clock
 * are static. Inside a pass {@link ClockBridge} answers from this loop; a test that reads or moves the clock outside a pass
 * adds {@link ClockBridgeExtension}.
 */
public final class WorldLoopExtension
        implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback, ParameterResolver {
    /** One lock with the clock: a test class that binds only one of them would still change the time of the other. */
    public static final String LOCK = ClockBridgeExtension.LOCK;

    public static final Instant WALL_START = Instant.parse("2026-01-05T12:00:00Z");
    public static final long SEED = 42L;
    public static final Duration REPLICATION_INTERVAL = Duration.ofMillis(50);
    public static final Duration MOVEMENT_INTERVAL = Duration.ofMillis(100);
    public static final Duration APPEARANCE_INTERVAL = Duration.ofMillis(100);

    /** Long enough that no aggregate comes due by itself: under a short interval a random id makes some runs save. */
    public static final Duration NO_WINDOW = Duration.ofDays(365_000);

    /** A linked save takes all its members in one pass, however slow the machine is. */
    public static final Duration IN_ONE_PASS = Duration.ofDays(1);

    private static final Namespace NAMESPACE = Namespace.create(WorldLoopExtension.class);
    private static final String WORLD = "world";
    private static final String PREVIOUS = "previous";

    private static final AtomicReference<Throwable> FAILURE = new AtomicReference<>();

    private static final AtomicInteger TEST = new AtomicInteger();

    private static volatile World current;

    private final boolean perTest;
    private final Instant wallStart;
    private final ZoneId zone;

    public WorldLoopExtension() {
        this(false, WALL_START, ZoneOffset.UTC);
    }

    private WorldLoopExtension(boolean perTest, Instant wallStart, ZoneId zone) {
        this.perTest = perTest;
        this.wallStart = wallStart;
        this.zone = zone;
    }

    /** A loop takes a periodic system name once, so a test that installs systems needs a loop of its own. */
    public static WorldLoopExtension perTest() {
        return perTest(WALL_START, ZoneOffset.UTC);
    }

    public static WorldLoopExtension perTest(Instant wallStart, ZoneId zone) {
        return new WorldLoopExtension(true, wallStart, zone);
    }

    // The loop logs a failed task and goes on; a test must see the failure, so it is carried out of the pass.
    public static void runInPass(Runnable body) {
        callInPass(() -> {
            body.run();
            return null;
        });
    }

    public static <T> T callInPass(Supplier<T> body) {
        final World world = bound();
        final AtomicReference<T> result = new AtomicReference<>();
        world.loop().execute(() -> {
            try {
                result.set(body.get());
            } catch (Throwable e) {
                fail(e);
            }
        });
        world.runPass();
        return result.get();
    }

    /** Only the first error is kept, until a pass of this extension throws it; {@code Loop.runPass} alone does not. */
    public static void fail(Throwable error) {
        FAILURE.compareAndSet(null, error);
    }

    public static int currentTest() {
        return TEST.get();
    }

    private static void throwFailure() {
        final Throwable failure = FAILURE.getAndSet(null);
        if (failure instanceof RuntimeException e) {
            throw e;
        } else if (failure instanceof Error e) {
            throw e;
        } else if (failure != null) {
            throw new IllegalStateException(failure);
        }
    }

    public static void passAfter(Duration step) {
        final World world = bound();
        world.clock().advance(step);
        world.runPass();
    }

    public static void drain(Collection<Runnable> executor) {
        while (!executor.isEmpty()) {
            final List<Runnable> queued = List.copyOf(executor);
            executor.clear();
            queued.forEach(Runnable::run);
            runInPass(() -> {});
        }
    }

    /**
     * Until nothing is left to write. A save that fails is tried again here and put right: whoever tests what a save writes
     * asserts that none has failed.
     */
    public static void settle(Queue<Runnable> executor) {
        passAfter(Duration.ZERO);
        while (!executor.isEmpty()) {
            while (!executor.isEmpty()) {
                executor.poll().run();
            }
            passAfter(Duration.ZERO);
        }
    }

    public static void assertNoJdbcOnTheLoop(JdbcOnLoopProbe probe) {
        assertThat(probe.statementsOnLoop()).as("statements on the loop").isEmpty();
        assertThat(probe.callsOnLoop()).as("JDBC calls on the loop").isZero();
    }

    // The deadline budget is real time: a slow machine would spend it and put due timers off to the next pass.
    static Loop newLoop(ManualGameClock clock) {
        final EngineProperties settings = EngineProperties.defaults().toBuilder()
                .deadlineBudget(Duration.ofDays(1))
                .inputBudget(Duration.ofDays(1))
                .passBudget(Duration.ofDays(1))
                .build();
        return new Loop(PartitionRuntime.WORLD, clock, SEED, settings, new SimpleMeterRegistry());
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        if (!perTest) {
            bind(context);
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        if (!perTest) {
            unbind(context);
        }
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        if (perTest) {
            bind(context);
        }
    }

    @Override
    public void afterEach(ExtensionContext context) {
        try {
            if (perTest) {
                unbind(context);
            } else {
                runInPass(WorldLoopExtension::letEverybodyIn);
            }
        } finally {
            TEST.incrementAndGet();
        }
    }

    // A test that never answers a statement over everybody's rows would hold up every load of the next one.
    private static void letEverybodyIn() {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        while (inFlight.isInFlight(OfflineRows.OF_EVERYBODY)) {
            inFlight.end(OfflineRows.OF_EVERYBODY);
        }
    }

    // Without it the class runs beside others and takes the loop away from one of them, which then fails now and again.
    private static void requireLock(Class<?> test) {
        for (Class<?> type = test; type != null; type = type.getEnclosingClass()) {
            if (AnnotationSupport.isAnnotated(type, Isolated.class)
                    || AnnotationSupport.findRepeatableAnnotations(type, ResourceLock.class).stream()
                            .anyMatch(lock -> LOCK.equals(lock.value()))) {
                return;
            }
        }
        throw new IllegalStateException(test.getName() + " needs @ResourceLock(WorldLoopExtension.LOCK)");
    }

    private void bind(ExtensionContext context) {
        requireLock(context.getRequiredTestClass());
        if (boundByEnclosingClass(context)) {
            return;
        }

        // One clock for the loop and the bridge, as on the server.
        final Optional<ManualGameClock> bridgeClock =
                perTest ? Optional.empty() : ClockBridgeExtension.clockOf(context);
        final ManualGameClock clock = bridgeClock.orElseGet(() -> new ManualGameClock(wallStart, zone));
        final World world = new World(clock, newLoop(clock));
        final StateReplication replication = new StateReplication(
                ReplicationProperties.builder()
                        .interval(REPLICATION_INTERVAL)
                        .movementInterval(MOVEMENT_INTERVAL)
                        .appearanceInterval(APPEARANCE_INTERVAL)
                        .passBudget(Duration.ofMillis(10))
                        .build(),
                new ReplicationMetrics(new SimpleMeterRegistry()),
                () -> 0,
                new StateViews());
        final ViewFilling filling = new ViewFilling(
                ViewProperties.builder()
                        .fillRate(DataSize.ofMegabytes(36))
                        .unsentLimit(DataSize.ofKilobytes(512))
                        .build(),
                Duration.ofMillis(10),
                () -> 0);
        final Previous previous = Previous.builder()
                .world(Optional.ofNullable(current))
                .loop(Optional.ofNullable(WorldPartition.swap(world.loop())))
                .replication(Optional.ofNullable(Replication.swap(replication)))
                .filling(Optional.ofNullable(Replication.swapFilling(filling)))
                .massWork(Optional.ofNullable(MassWork.swap(new MassWork(() -> 0))))
                .clock(FixedClockBinding.bindLoopsIfUnbound(clock))
                .build();
        current = world;
        installWriteBehind(world);
        world.loop().execute(() -> {
            replication.install(world.loop());
            filling.install(world.loop());
        });
        world.runPass();

        final ExtensionContext.Store store = context.getStore(NAMESPACE);
        store.put(WORLD, world);
        store.put(PREVIOUS, previous);
    }

    // Writes run at once and reach no database: a test that saves an aggregate gives it writers of its own.
    private static void installWriteBehind(World world) {
        final AggregateWriter writer = new AggregateWriter(
                mock(JdbcTemplate.class),
                mock(PlatformTransactionManager.class),
                Runnable::run,
                new SimpleMeterRegistry());
        world.loop().execute(() -> install(writer, world.loop()));
        world.runPass();
    }

    public static void installWriteBehind(AggregateWriter writer) {
        runInPass(() -> {
            dropAggregates();
            install(writer, WorldPartition.loop());
        });
    }

    // The window of an aggregate is a timer of the loop: left armed, it keeps what earlier tests loaded in memory.
    private static void dropAggregates() {
        final WriteBehind writeBehind = WorldPartition.writeBehind();
        writeBehind.aggregates().forEach(aggregate -> writeBehind.unregister(aggregate.id()));
    }

    // Each registry of a test hands out the same first ids, so an object left behind would be found in place of the
    // one a later test adds.
    private static void emptyTheWorld() {
        app.l2nx.highfive.entity.World.getVisibleObjects().forEach(app.l2nx.highfive.entity.World::removeObject);
        LiveItems.forgetAll();
    }

    private static void install(AggregateWriter writer, Loop loop) {
        WorldPartition.install(new WriteBehind(
                writer, WorldPartition.inFlightAggregates(), loop, NO_WINDOW, IN_ONE_PASS, new SimpleMeterRegistry()));
    }

    private static void unbind(ExtensionContext context) {
        if (boundByEnclosingClass(context)) {
            return;
        }

        final World world = context.getStore(NAMESPACE).get(WORLD, World.class);
        world.loop().execute(WorldLoopExtension::dropAggregates);
        world.loop().execute(WorldLoopExtension::emptyTheWorld);
        try {
            world.runPass();
        } finally {
            restore(context.getStore(NAMESPACE).get(PREVIOUS, Previous.class));
        }
    }

    private static void restore(Previous previous) {
        current = previous.world().orElse(null);
        WorldPartition.swap(previous.loop().orElse(null));
        Replication.swap(previous.replication().orElse(null));
        Replication.swapFilling(previous.filling().orElse(null));
        MassWork.swap(previous.massWork().orElse(null));
        previous.clock().ifPresent(FixedClockBinding::close);
    }

    private static boolean boundByEnclosingClass(ExtensionContext context) {
        return context.getParent()
                .map(parent -> parent.getStore(NAMESPACE).get(WORLD) != null)
                .orElse(false);
    }

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        return parameterContext.getParameter().getType() == Loop.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        return extensionContext.getStore(NAMESPACE).get(WORLD, World.class).loop();
    }

    private static World bound() {
        final World world = current;
        if (world == null) {
            throw new IllegalStateException("No world loop is bound: the test class lacks WorldLoopExtension");
        }
        return world;
    }

    private record World(ManualGameClock clock, Loop loop) {
        // A test may have run a pass of the resolved loop itself, at a later time than the clock reads.
        void runPass() {
            loop.runPass(Math.max(loop.getPassTime(), clock.gameMillis()));
            throwFailure();
        }
    }

    @Builder
    private record Previous(
            Optional<World> world,
            Optional<Loop> loop,
            Optional<StateReplication> replication,
            Optional<ViewFilling> filling,
            Optional<MassWork> massWork,
            Optional<FixedClockBinding> clock) {}
}
