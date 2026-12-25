/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * What a player waits for before it is in the world. On threads of its own: the saves of everybody who plays would stand in front of it
 * on Boot's executor. The connection pool has a connection for each of these threads as well.
 */
public final class EntryQueries implements DisposableBean {
    /** More hardly read faster: 147 full characters a second with one, 273 with four, 341 with twelve, on 4 cores with the database. */
    static final int THREADS = 4;

    private final BackgroundQueries queries;
    private final Runnable stop;

    private EntryQueries(Executor executor, Runnable stop) {
        this.queries = new BackgroundQueries(executor, null);
        this.stop = stop;
    }

    /** On the threads of somebody else. */
    public static EntryQueries on(Executor executor) {
        return new EntryQueries(executor, () -> {});
    }

    public static EntryQueries onOwnThreads() {
        final ThreadPoolTaskExecutor threads = new ThreadPoolTaskExecutor();
        threads.setCorePoolSize(THREADS);
        threads.setMaxPoolSize(THREADS);
        threads.setThreadNamePrefix("l2nx-entry-");
        threads.setWaitForTasksToCompleteOnShutdown(true);
        threads.initialize();
        return new EntryQueries(threads, threads::shutdown);
    }

    /** As {@link BackgroundQueries#run(Supplier, Executor, Consumer, Consumer)}. */
    public <T> void run(Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Consumer<Throwable> onFailure) {
        queries.run(query, resultLoop, onResult, onFailure);
    }

    @Override
    public void destroy() {
        stop.run();
    }
}
