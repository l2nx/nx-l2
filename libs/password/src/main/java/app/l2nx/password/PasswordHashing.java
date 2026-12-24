/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/**
 * Each hash holds 19 MiB of heap and a core for its whole run, so the thread count bounds how many run at once and the
 * queue bounds the wait.
 */
@Slf4j
public final class PasswordHashing implements AutoCloseable {
    private static final String NAME = "l2nx-password";

    private final ExecutorService executor;

    public PasswordHashing(PasswordProperties properties, MeterRegistry registry) {
        final int threads = properties.hashesAtOnce();
        log.info("Checks {} passwords at once, {} more may wait", threads, properties.maxQueuedHashes());
        executor = ExecutorServiceMetrics.monitor(
                registry,
                new ThreadPoolExecutor(
                        threads,
                        threads,
                        0,
                        TimeUnit.SECONDS,
                        new ArrayBlockingQueue<>(properties.maxQueuedHashes()),
                        Thread.ofPlatform().name(NAME + "-", 0).factory()),
                NAME);
    }

    /** @throws PasswordHashRefusedException when too many wait already or the server stops; {@code work} does not run */
    public void execute(Runnable work) {
        try {
            executor.execute(work);
        } catch (RejectedExecutionException e) {
            throw new PasswordHashRefusedException(e);
        }
    }

    /**
     * Blocks until {@code work} has run: never call it on a loop thread.
     *
     * @throws PasswordHashRefusedException as {@link #execute}
     */
    <T> T call(Supplier<T> work) {
        try {
            return executor.submit(work::get).get();
        } catch (RejectedExecutionException e) {
            throw new PasswordHashRefusedException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for a password hash", e);
        } catch (ExecutionException e) {
            switch (e.getCause()) {
                case RuntimeException failure -> throw failure;
                case Error error -> throw error;
                default -> throw new IllegalStateException("Password hash failed", e);
            }
        }
    }

    @Override
    public void close() {
        executor.close();
    }
}
