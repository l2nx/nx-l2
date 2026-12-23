/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.ServerExitCode;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.WorldShutdown;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Loads the world in the loop's startup pass, so a load failure fails the start before the game port opens. The
 * shutdown work is also a loop shutdown hook, since a dead loop thread stops the loop before this stop; it runs once.
 * Unless a pass hangs, the stop waits for every aggregate to commit as long as the database takes any
 * ({@link LastSavesLimit}): lost progress is worse than a long stop.
 */
@Slf4j
@RequiredArgsConstructor
@Component
class WorldLifecycle implements SmartLifecycle {
    static final int PHASE = PartitionRuntime.PHASE + 256;

    private static final Duration LOAD_WARNING = Duration.ofMinutes(2);
    /** The port opens then even if the world still lags: one task that is always slow must not keep everybody out. */
    private static final Duration CATCH_UP_LIMIT = Duration.ofSeconds(30);

    private static final Duration HANG_CHECK = Duration.ofSeconds(1);

    private final PartitionRuntime runtime;
    private final WorldLoader loader;
    private final WorldShutdown shutdown;
    private final WorldGauges gauges;
    private final ItemsOnGroundManager groundItems;
    private final List<WorldSystem> systems;
    private final PersistenceProperties persistence;
    private final ServerExit serverExit;
    private volatile boolean running;
    // The stop's own passes, which save and disconnect everyone, may take longer than any limit for a hung one.
    private volatile boolean stopWorks;
    private boolean worldShutDown;

    @Override
    public void start() {
        final Loop world = runtime.world();
        WorldPartition.bind(world);
        final CompletableFuture<Void> loaded = new CompletableFuture<>();
        final CompletableFuture<Optional<String>> caughtUp = new CompletableFuture<>();
        final Runnable load = () -> {
            load(world);
            world.whenCaughtUp(CATCH_UP_LIMIT, caughtUp::complete);
        };
        if (!world.offerStartup(_ -> runInto(loaded, load))) {
            throw new IllegalStateException("The world loop stopped before the world was loaded");
        }
        awaitLoad(world, loaded);
        // What came due during the load runs now, before the port opens and somebody has to wait for it.
        caughtUp.join()
                .ifPresent(lag -> log.warn(
                        "The world still lags {} s after the load, the port opens nevertheless: {}",
                        CATCH_UP_LIMIT.toSeconds(),
                        lag));
        running = true;
    }

    @Override
    public void stop() {
        final Loop world = WorldPartition.loop();
        try {
            final CompletableFuture<Void> done = new CompletableFuture<>();
            try {
                WorldPartition.offer(() -> stopWork(done, () -> saveAllThenShutDown(done)));
            } catch (RejectedExecutionException e) {
                log.warn("The world loop stopped before the server; the world shutdown ran in its shutdown hooks");
                return;
            }
            awaitShutdown(world, done);
        } finally {
            running = false;
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return PHASE;
    }

    private void load(Loop loop) {
        gauges.install(loop);
        systems.forEach(system -> system.install(loop));
        loader.load();
        loop.addShutdownHook(_ -> shutDownInHook());
    }

    /**
     * The saves write every character's memory, so they wait for the value transactions in flight; the disconnects
     * come only after every commit, since a party member leaving changes the rows of the others. A database that does not
     * take them ends the wait some time.
     */
    private void saveAllThenShutDown(CompletableFuture<Void> done) {
        final LastSavesLimit limit =
                new LastSavesLimit(persistence, unsaved -> stopWork(done, () -> shutDownUnsaved(done, unsaved)));
        done.whenComplete((_, _) -> limit.end());
        WorldPartition.writeBehind().endWindows();
        // Its first save, for a stop that never comes to the last ones.
        groundItems.saveAll();
        // A load still reading builds its character after the saves; the stopped input starts no new one.
        WorldPartition.loadedCharacters().whenNoneLoading(step(limit, done, () -> {
            // Before the wait: a lost connection among it begins a save.
            MassWork.finish();
            whenNoneInFlight(WorldPartition.inFlightAggregates(), step(limit, done, () -> {
                leaveAll();
                WorldPartition.writeBehind().saveAll(step(limit, done, () -> shutDownWorldThen(done)));
            }));
        }));
    }

    private Runnable step(LastSavesLimit limit, CompletableFuture<Void> done, Runnable work) {
        return () -> {
            if (!limit.isOver()) {
                stopWork(done, work);
            }
        };
    }

    private void shutDownUnsaved(CompletableFuture<Void> done, int unsaved) {
        serverExit.endWith(ServerExitCode.UNSAVED);
        shutDownWorld();
        // Once more at the end: whoever has asked for a shutdown learns it from the log only.
        log.error("The world has stopped, {} holders of rows are not known to be saved; the list is above", unsaved);
        done.complete(null);
    }

    // Before the saves, which are the last ones: the disconnects that follow save nobody again.
    private void leaveAll() {
        groundItems.saveAll();
        World.getPlayers().forEach(PlayerLifecycles.current()::leaving);
    }

    static void whenNoneInFlight(InFlightAggregates inFlight, Runnable done) {
        final Set<UUID> left = inFlight.aggregates();
        if (left.isEmpty()) {
            done.run();
            return;
        }
        final int[] waiting = {left.size()};
        for (UUID aggregateId : left) {
            inFlight.whenIdle(aggregateId, () -> {
                waiting[0]--;
                if (waiting[0] == 0) {
                    whenNoneInFlight(inFlight, done);
                }
            });
        }
    }

    private void stopWork(CompletableFuture<Void> done, Runnable work) {
        stopWorks = true;
        try {
            work.run();
        } catch (RuntimeException | Error e) {
            done.completeExceptionally(e);
        } finally {
            stopWorks = false;
        }
    }

    // The shutdown's own writes run off the loop; they commit before the stop returns.
    private void shutDownWorldThen(CompletableFuture<Void> done) {
        shutDownWorld();
        whenNoneInFlight(WorldPartition.inFlightAggregates(), () -> done.complete(null));
    }

    // A stopping loop runs no more timers or outcomes to wait for: the saves start with their diffs taken now, before
    // any disconnect changes memory.
    private void shutDownInHook() {
        if (!worldShutDown) {
            MassWork.finish();
            leaveAll();
            WorldPartition.writeBehind().startLastSaves();
            shutDownWorld();
        }
    }

    private void shutDownWorld() {
        if (!worldShutDown) {
            worldShutDown = true;
            shutdown.run();
        }
    }

    // An Error is handed over too: thrown on the loop it would kill the loop thread instead of failing the caller.
    private static void runInto(CompletableFuture<Void> done, Runnable work) {
        try {
            work.run();
            done.complete(null);
        } catch (RuntimeException | Error e) {
            done.completeExceptionally(e);
        }
    }

    // The watchdog does not see the startup pass and no limit fits every load, so a long one only warns.
    private static void awaitLoad(Loop world, CompletableFuture<Void> loaded) {
        Duration waited = Duration.ZERO;
        while (!await(loaded, LOAD_WARNING)) {
            waited = waited.plus(LOAD_WARNING);
            log.warn(
                    "The world has been loading for {} min",
                    waited.toMinutes(),
                    world.stack("The world loop is loading here"));
        }
    }

    /**
     * Gives up, without the save, once a pass other than the stop's own has held the stop for the stop timeout: a pass
     * that never ends would keep the process alive for good.
     */
    private void awaitShutdown(Loop world, CompletableFuture<Void> done) {
        Duration waited = Duration.ZERO;
        while (!await(done, HANG_CHECK)) {
            waited = waited.plus(HANG_CHECK);
            final Duration limit = runtime.getStopTimeout();
            if (!stopWorks
                    && (waited.compareTo(limit) > 0)
                    && (world.runningPassTime().compareTo(limit) > 0)) {
                log.error(
                        "The world loop has hung for {} s; the server stops without saving the world",
                        world.runningPassTime().toSeconds(),
                        world.stack("The world loop hangs here"));
                return;
            }
        }
    }

    private static boolean await(CompletableFuture<Void> done, Duration timeout) {
        try {
            return done.thenApply(_ -> true)
                    .completeOnTimeout(false, timeout.toMillis(), TimeUnit.MILLISECONDS)
                    .join();
        } catch (CompletionException e) {
            switch (e.getCause()) {
                case RuntimeException failure -> throw failure;
                case Error failure -> throw failure;
                case null, default -> throw e;
            }
        }
    }
}
