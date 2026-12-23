/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.ServerExitCode;
import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.WorldShutdown;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldLifecycleTest {
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(5);
    private static final long WAIT_SECONDS = 5;
    private static final int PLAYER_ID = 0x7ffe_0001;

    private static final PersistenceProperties LIMITS = new PersistenceProperties(
            Duration.ofSeconds(30), Duration.ofMillis(5), Duration.ofSeconds(3), Duration.ofSeconds(10));

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ServerExit serverExit = mock(ServerExit.class);
    private final PartitionRuntime runtime = runtime(STOP_TIMEOUT);
    private final WorldLoader loader = mock(WorldLoader.class);
    private final WorldShutdown shutdown = mock(WorldShutdown.class);
    private final WorldGauges gauges = new WorldGauges(registry);
    private final ItemsOnGroundManager groundItems = mock(ItemsOnGroundManager.class);
    private final WorldSystem system = mock(WorldSystem.class);
    // Writes run at once on the calling thread and reach no database: an aggregate gets a writer of its own.
    private final WorldSystem writeBehind = loop -> WorldPartition.install(new WriteBehind(
            new AggregateWriter(
                    mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), Runnable::run, registry),
            WorldPartition.inFlightAggregates(),
            loop,
            WorldLoopExtension.NO_WINDOW,
            WorldLoopExtension.IN_ONE_PASS,
            registry));
    private final WorldLifecycle lifecycle = new WorldLifecycle(
            runtime, loader, shutdown, gauges, groundItems, List.of(system, writeBehind), LIMITS, serverExit);

    private Loop previous;
    private MassWork previousWork;

    @BeforeEach
    void startTheRuntime() {
        previous = WorldPartition.swap(null);
        previousWork = MassWork.swap(new MassWork(() -> 0));
        runtime.start();
    }

    @AfterEach
    void stopTheRuntime() {
        runtime.stop();
        WorldPartition.swap(previous);
        MassWork.swap(previousWork);
    }

    @Nested
    class Start {
        @Test
        void start_shouldLoadInAStartupPassOfTheWorldLoop() {
            final AtomicReference<Loop> loadedOn = new AtomicReference<>();
            doAnswer(invocation -> {
                        loadedOn.set(Loop.current());
                        return null;
                    })
                    .when(loader)
                    .load();

            lifecycle.start();

            assertThat(loadedOn.get()).isSameAs(runtime.world());
            assertThat(lifecycle.isRunning()).isTrue();
        }

        @Test
        void start_shouldPublishTheOnlinePlayers_fromTheStartupPassOn() throws Exception {
            final AtomicInteger expected = new AtomicInteger();
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(PLAYER_ID);
            when(player.isPlayer()).thenReturn(true);
            when(player.controller()).thenReturn(player);
            doAnswer(invocation -> {
                        expected.set(World.getPlayers().size() + 1);
                        World.addObject(player);
                        return null;
                    })
                    .when(loader)
                    .load();

            Throwable failure = null;
            try {
                lifecycle.start();
                // The startup pass flushes after the load completes, so a later pass has seen its flush.
                onTheWorldLoop(() -> {});

                assertThat(registry.get("l2nx.players.online").gauge().value()).isEqualTo(expected.get());
            } catch (Throwable e) {
                failure = e;
                throw e;
            } finally {
                // A failed start leaves no loop to clean up on; that cleanup error must not hide the failure.
                try {
                    onTheWorldLoop(() -> World.removeObject(player));
                } catch (Exception cleanup) {
                    if (failure == null) {
                        throw cleanup;
                    }
                    failure.addSuppressed(cleanup);
                }
            }
        }

        @Test
        void start_shouldInstallTheWorldSystemsInTheStartupPass_beforeTheLoad() {
            final AtomicReference<Loop> installedOn = new AtomicReference<>();
            doAnswer(invocation -> {
                        installedOn.set(Loop.current());
                        return null;
                    })
                    .when(system)
                    .install(runtime.world());

            lifecycle.start();

            assertThat(installedOn.get()).isSameAs(runtime.world());
            final InOrder order = inOrder(system, loader);
            order.verify(system).install(runtime.world());
            order.verify(loader).load();
        }

        /** The port opens after the start: whoever comes in then must not wait for what the load has left behind. */
        @Test
        void start_shouldEndOnlyAfterWhatCameDueDuringTheLoad() {
            final AtomicInteger ran = new AtomicInteger();
            doAnswer(invocation -> {
                        final Loop world = Loop.current();
                        world.execute(ran::incrementAndGet);
                        world.schedule(ran::incrementAndGet, 0, TimeUnit.MILLISECONDS);
                        return null;
                    })
                    .when(loader)
                    .load();

            lifecycle.start();

            assertThat(ran).hasValue(2);
        }

        @Test
        void start_shouldBindTheWorldPartition() {
            lifecycle.start();

            assertThat(WorldPartition.loop()).isSameAs(runtime.world());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.partition.WorldLifecycleTest#failures")
        void start_shouldThrowTheLoadFailure_whenTheLoadFails(Throwable failure) throws Exception {
            doThrow(failure).when(loader).load();

            assertThatThrownBy(lifecycle::start).isSameAs(failure);

            assertThat(lifecycle.isRunning()).isFalse();
            final CompletableFuture<Void> ran = new CompletableFuture<>();
            runtime.world().execute(() -> ran.complete(null));
            ran.get(WAIT_SECONDS, TimeUnit.SECONDS);
        }
    }

    @Nested
    class Stop {
        private static final Duration SHORT = Duration.ofMillis(100);

        @Test
        void stop_shouldReturnWithoutTheSave_whenAPassNeverEnds() throws Exception {
            final PartitionRuntime impatient = runtime(SHORT);
            impatient.start();
            final CountDownLatch release = new CountDownLatch(1);
            final CountDownLatch hung = new CountDownLatch(1);
            try {
                final WorldLifecycle world = new WorldLifecycle(
                        impatient,
                        loader,
                        shutdown,
                        gauges,
                        groundItems,
                        List.of(system, writeBehind),
                        LIMITS,
                        serverExit);
                world.start();
                WorldPartition.offer(() -> {
                    hung.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                assertThat(hung.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();

                assertTimeoutPreemptively(Duration.ofSeconds(WAIT_SECONDS), (Executable) world::stop);

                assertThat(world.isRunning()).isFalse();
                verify(shutdown, never()).run();
            } finally {
                release.countDown();
                impatient.stop();
            }
        }

        @Test
        void stop_shouldWaitForItsOwnWork_howeverLongThePassTakes() {
            final PartitionRuntime impatient = runtime(SHORT);
            impatient.start();
            final AtomicBoolean saved = new AtomicBoolean();
            doAnswer(invocation -> {
                        Thread.sleep(2_500);
                        saved.set(true);
                        return null;
                    })
                    .when(shutdown)
                    .run();
            try {
                final WorldLifecycle world = new WorldLifecycle(
                        impatient,
                        loader,
                        shutdown,
                        gauges,
                        groundItems,
                        List.of(system, writeBehind),
                        LIMITS,
                        serverExit);
                world.start();

                world.stop();

                assertThat(saved).isTrue();
            } finally {
                impatient.stop();
            }
        }

        @Test
        void stop_shouldWaitForTheValueTransactionInFlight_withoutATimeLimit() throws Exception {
            lifecycle.start();
            final UUID characterId = EntityIds.next();
            final AtomicBoolean ended = new AtomicBoolean();
            final AtomicBoolean endedBeforeShutdown = new AtomicBoolean();
            onTheWorldLoop(() -> {
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    ended.set(true);
                                    WorldPartition.inFlightAggregates().end(characterId);
                                },
                                1_500,
                                TimeUnit.MILLISECONDS);
            });
            doAnswer(invocation -> {
                        endedBeforeShutdown.set(ended.get());
                        return null;
                    })
                    .when(shutdown)
                    .run();

            lifecycle.stop();

            assertThat(endedBeforeShutdown).isTrue();
        }

        @Test
        void stop_shouldShutTheWorldDown_onlyAfterEveryAggregateCommitted() throws Exception {
            lifecycle.start();
            final RowWriter writer = new RowWriter(1);
            registerChanged(writer);
            final List<Integer> writtenAtShutdown = new ArrayList<>();
            doAnswer(invocation -> {
                        writtenAtShutdown.addAll(writer.written);
                        return null;
                    })
                    .when(shutdown)
                    .run();

            lifecycle.stop();

            assertThat(writer.attempts).isEqualTo(2);
            assertThat(writtenAtShutdown).containsExactly(2);
            verify(serverExit, never()).endWith(any());
        }

        @Test
        void stop_shouldEndWithACodeOfItsOwn_whenOneSaveNeverSucceeds() throws Exception {
            lifecycle.start();
            final RowWriter hopeless = new RowWriter(Integer.MAX_VALUE);
            final RowWriter other = new RowWriter(0);
            registerChanged(hopeless);
            registerChanged(other);

            assertTimeoutPreemptively(Duration.ofSeconds(8), (Executable) lifecycle::stop);

            assertThat(other.written).containsExactly(2);
            final InOrder order = inOrder(serverExit, shutdown);
            order.verify(serverExit).endWith(ServerExitCode.UNSAVED);
            order.verify(shutdown).run();
        }

        @Test
        void stop_shouldEnd_whenATransactionInFlightNeverDoes() throws Exception {
            lifecycle.start();
            onTheWorldLoop(() -> WorldPartition.inFlightAggregates().tryBegin(EntityIds.next()));

            assertTimeoutPreemptively(Duration.ofSeconds(8), (Executable) lifecycle::stop);

            verify(serverExit).endWith(ServerExitCode.UNSAVED);
            verify(shutdown).run();
        }

        @Test
        void stop_shouldEnd_whenAWriteTheShutdownHasStartedNeverDoes() {
            lifecycle.start();
            doAnswer(_ -> WorldPartition.inFlightAggregates().tryBegin(EntityIds.next()))
                    .when(shutdown)
                    .run();

            assertTimeoutPreemptively(Duration.ofSeconds(8), (Executable) lifecycle::stop);

            verify(serverExit).endWith(ServerExitCode.UNSAVED);
            verify(shutdown).run();
        }

        @Test
        void stop_shouldSaveACharacterWhoseLoadWasInProgress_beforeTheShutdown() throws Exception {
            lifecycle.start();
            final UUID characterId = EntityIds.next();
            final RowWriter writer = new RowWriter(0);
            onTheWorldLoop(() -> {
                WorldPartition.loadedCharacters().startLoading(characterId);
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    register(writer);
                                    WorldPartition.loadedCharacters().loadEnded(characterId);
                                },
                                500,
                                TimeUnit.MILLISECONDS);
            });
            final List<Integer> writtenAtShutdown = new ArrayList<>();
            doAnswer(invocation -> {
                        writtenAtShutdown.addAll(writer.written);
                        return null;
                    })
                    .when(shutdown)
                    .run();

            lifecycle.stop();

            assertThat(writtenAtShutdown).containsExactly(2);
        }

        @Test
        void stop_shouldReturn_onlyAfterTheWritesTheShutdownStarted() {
            lifecycle.start();
            final UUID characterId = EntityIds.next();
            final AtomicBoolean ended = new AtomicBoolean();
            doAnswer(invocation -> {
                        WorldPartition.inFlightAggregates().tryBegin(characterId);
                        WorldPartition.loop()
                                .schedule(
                                        () -> {
                                            ended.set(true);
                                            WorldPartition.inFlightAggregates().end(characterId);
                                        },
                                        500,
                                        TimeUnit.MILLISECONDS);
                        return null;
                    })
                    .when(shutdown)
                    .run();

            lifecycle.stop();

            assertThat(ended).isTrue();
        }

        @Test
        void stop_shouldRunTheShutdownOnTheWorldLoop_beforeReturning() {
            lifecycle.start();
            final AtomicReference<Loop> shutDownOn = new AtomicReference<>();
            doAnswer(invocation -> {
                        shutDownOn.set(Loop.current());
                        return null;
                    })
                    .when(shutdown)
                    .run();

            lifecycle.stop();

            assertThat(shutDownOn.get()).isSameAs(runtime.world());
            assertThat(lifecycle.isRunning()).isFalse();
        }

        @Test
        void stop_shouldLeaveTheShutdownToTheLoopsHooks_whenTheWorldLoopStoppedFirst() {
            lifecycle.start();
            final AtomicReference<Loop> shutDownOn = new AtomicReference<>();
            doAnswer(invocation -> {
                        shutDownOn.set(Loop.current());
                        return null;
                    })
                    .when(shutdown)
                    .run();
            final Loop world = runtime.world();
            runtime.stop();

            lifecycle.stop();

            assertThat(shutDownOn.get()).isSameAs(world);
            verify(shutdown).run();
            assertThat(lifecycle.isRunning()).isFalse();
        }

        @Test
        void stop_shouldStartTheSavesBeforeTheShutdown_whenTheWorldLoopStoppedFirst() throws Exception {
            lifecycle.start();
            final RowWriter writer = new RowWriter(0);
            registerChanged(writer);
            final List<Integer> writtenAtShutdown = new ArrayList<>();
            doAnswer(invocation -> {
                        writtenAtShutdown.addAll(writer.written);
                        return null;
                    })
                    .when(shutdown)
                    .run();

            runtime.stop();
            lifecycle.stop();

            assertThat(writtenAtShutdown).containsExactly(2);
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void stop_shouldSaveTheGroundAndLetTheSlicesLeave_beforeTheSaves(boolean loopStopsFirst) throws Exception {
            final PlayerLifecycle slice = mock(PlayerLifecycle.class);
            final WorldLifecycle withSlice = new WorldLifecycle(
                    runtime,
                    loader,
                    shutdown,
                    gauges,
                    groundItems,
                    List.of(new PlayerLifecycles(List.of(slice)), writeBehind),
                    LIMITS,
                    serverExit);
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(PLAYER_ID);
            when(player.isPlayer()).thenReturn(true);
            when(player.controller()).thenReturn(player);
            final RowWriter writer = new RowWriter(0);
            final List<String> steps = new ArrayList<>();
            doAnswer(invocation -> steps.add("ground after " + writer.written.size() + " rows"))
                    .when(groundItems)
                    .saveAll();
            doAnswer(invocation -> steps.add("left after " + writer.written.size() + " rows"))
                    .when(slice)
                    .leaving(player);
            doAnswer(invocation -> {
                        steps.add("shut down after " + writer.written.size() + " rows");
                        PlayerLifecycles.current().leaving(player);
                        World.removeObject(player);
                        return null;
                    })
                    .when(shutdown)
                    .run();
            withSlice.start();
            try {
                registerChanged(writer);
                onTheWorldLoop(() -> {
                    World.addObject(player);
                    PlayerLifecycles.current().entered(player);
                });

                if (loopStopsFirst) {
                    runtime.stop();
                }
                withSlice.stop();

                assertThat(steps)
                        .containsExactly(Stream.of(
                                        // A stop that may never come to the last saves writes the ground first of all.
                                        loopStopsFirst ? null : "ground after 0 rows",
                                        "ground after 0 rows",
                                        "left after 0 rows",
                                        "shut down after 1 rows")
                                .filter(Objects::nonNull)
                                .toArray(String[]::new));
            } finally {
                new PlayerLifecycles(List.of()).install(null);
            }
        }

        @Test
        void stop_shouldShutTheWorldDownOnce_whenTheLoopStopsAfterwards() {
            lifecycle.start();

            lifecycle.stop();
            runtime.stop();

            verify(shutdown).run();
        }

        @Test
        void stop_shouldNotShutTheWorldDown_whenTheLoadFailed() {
            doThrow(new IllegalStateException("thrown by the test"))
                    .when(loader)
                    .load();
            assertThatThrownBy(lifecycle::start).isInstanceOf(IllegalStateException.class);

            runtime.stop();

            verify(shutdown, never()).run();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.partition.WorldLifecycleTest#failures")
        void stop_shouldThrowTheShutdownFailure_whenTheShutdownFails(Throwable failure) {
            lifecycle.start();
            doThrow(failure).when(shutdown).run();

            assertThatThrownBy(lifecycle::stop).isSameAs(failure);

            assertThat(lifecycle.isRunning()).isFalse();
            verify(shutdown).run();
        }
    }

    private PartitionRuntime runtime(Duration stopTimeout) {
        return new PartitionRuntime(
                EngineProperties.defaults(),
                new SystemGameClock(Clock.systemUTC()),
                registry,
                () -> 42L,
                new ServerExit(new GenericApplicationContext()),
                stopTimeout);
    }

    private void onTheWorldLoop(Runnable work) throws Exception {
        CompletableFuture.runAsync(work, runtime.world()::execute).get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    private record TestAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "test";
        }
    }

    private void registerChanged(RowWriter writer) throws Exception {
        onTheWorldLoop(() -> register(writer));
    }

    private static void register(RowWriter writer) {
        WorldPartition.writeBehind()
                .register(new TestAggregate(
                        EntityIds.next(),
                        List.of(new AggregatePart<>(
                                "test_rows", Map.of(), () -> Map.of("level", 2), writer, held -> Map.of()))));
    }

    private static final class RowWriter implements PartWriter<Integer> {
        private final List<Integer> written = new ArrayList<>();
        private final int failures;
        private int attempts;

        private RowWriter(int failures) {
            this.failures = failures;
        }

        @Override
        public List<Integer> insert(List<Integer> rows) {
            attempts++;
            if (attempts <= failures) {
                throw new IllegalStateException("database down");
            }
            written.addAll(rows);
            return rows;
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            return insert(rows);
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    static Stream<Throwable> failures() {
        return Stream.of(new IllegalStateException("thrown by the test"), new AssertionError("thrown by the test"));
    }
}
