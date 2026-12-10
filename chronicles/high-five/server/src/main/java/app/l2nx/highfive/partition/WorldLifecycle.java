/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.WorldShutdown;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Loads the world in the loop's startup pass, so a load failure fails the start before the game port opens. The
 * shutdown work is also a loop shutdown hook, since a dead loop thread stops the loop before this stop; it runs once.
 * The stop waits without a time limit until every aggregate committed: lost progress is worse than a long stop.
 */
@Slf4j
@RequiredArgsConstructor
@Component
class WorldLifecycle implements SmartLifecycle {
    static final int PHASE = PartitionRuntime.PHASE + 256;

    private final PartitionRuntime runtime;
    private final WorldLoader loader;
    private final WorldShutdown shutdown;
    private final OnlinePlayersGauge onlinePlayers;
    private final List<WorldSystem> systems;
    private volatile boolean running;
    private boolean worldShutDown;

    @Override
    public void start() {
        final Loop world = runtime.world();
        WorldPartition.bind(world);
        final CompletableFuture<Void> loaded = new CompletableFuture<>();
        if (!world.offerStartup(loop -> runInto(loaded, () -> load(loop)))) {
            throw new IllegalStateException("The world loop stopped before the world was loaded");
        }
        await(loaded);
        running = true;
    }

    @Override
    public void stop() {
        try {
            final CompletableFuture<Void> done = new CompletableFuture<>();
            try {
                // A load still reading builds its character after the saves; the stopped input starts no new one.
                WorldPartition.offer(() -> WorldPartition.loadedCharacters().whenNoneLoading(() -> {
                    try {
                        saveAllThen(() -> shutDownWorldThen(done));
                    } catch (RuntimeException | Error e) {
                        done.completeExceptionally(e);
                    }
                }));
            } catch (RejectedExecutionException e) {
                log.warn("The world loop stopped before the server; the world shutdown ran in its shutdown hooks");
                return;
            }
            await(done);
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
        onlinePlayers.install(loop);
        systems.forEach(system -> system.install(loop));
        loader.load();
        loop.addShutdownHook(_ -> shutDownInHook());
    }

    /**
     * The saves write every character's memory, so they wait for the value transactions in flight; the disconnects
     * come only after every commit, since a party member leaving changes the rows of the others.
     */
    private static void saveAllThen(Runnable afterAllCommitted) {
        whenNoneInFlight(
                WorldPartition.inFlightAggregates(),
                () -> WorldPartition.writeBehind().saveAll(afterAllCommitted));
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

    // The shutdown's own writes (offline marks) run off the loop; they commit before the stop returns.
    private void shutDownWorldThen(CompletableFuture<Void> done) {
        try {
            shutDownWorld();
        } catch (RuntimeException | Error e) {
            done.completeExceptionally(e);
            return;
        }
        whenNoneInFlight(WorldPartition.inFlightAggregates(), () -> done.complete(null));
    }

    // A stopping loop runs no more timers or outcomes to wait for: the saves start with their diffs taken now, before
    // any disconnect changes memory.
    private void shutDownInHook() {
        if (!worldShutDown) {
            WorldPartition.writeBehind().saveAll(() -> {});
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

    private static void await(CompletableFuture<Void> done) {
        try {
            done.join();
        } catch (CompletionException e) {
            switch (e.getCause()) {
                case RuntimeException failure -> throw failure;
                case Error failure -> throw failure;
                case null, default -> throw e;
            }
        }
    }
}
