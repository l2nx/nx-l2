/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedTransferQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * Looks for ways over the terrain beside the world loop. Threads of its own: on those of the saves the processor work of a
 * search would hold up the writes. Two, so that one long search leaves the other half free. No {@code Executor} itself: next to
 * a bean of that type Spring Boot makes no task executor, and nothing would be saved.
 */
@Component
public final class PathSearchThreads implements DisposableBean {
    private static final String NAME = "l2nx-path-search";
    private static final int THREADS = 2;

    private final ExecutorService threads;

    PathSearchThreads(MeterRegistry registry) {
        final ThreadPoolExecutor pool = new ThreadPoolExecutor(
                THREADS,
                THREADS,
                0,
                TimeUnit.SECONDS,
                // No bound: whoever hands out searches counts them, a refusal here would be an exception for
                // each
                // click. No lock: a search thread may lose its processor while it holds one, and the loop
                // waits.
                new LinkedTransferQueue<>(),
                // Made by the loop, whose priority they would take over.
                Thread.ofPlatform()
                        .name(NAME + "-", 0)
                        .daemon(true)
                        .priority(Thread.NORM_PRIORITY)
                        .factory());
        // Else the first clicks would start them, on the loop.
        pool.prestartAllCoreThreads();
        threads = ExecutorServiceMetrics.monitor(registry, pool, NAME);
    }

    public void execute(Runnable search) {
        threads.execute(search);
    }

    /** After the loop has stopped: nobody is left to walk. */
    @Override
    public void destroy() {
        threads.shutdownNow();
    }
}
