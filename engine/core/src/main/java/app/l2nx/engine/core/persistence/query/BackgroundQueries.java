/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;

/**
 * Runs database work that moves no value (reads, read marks, deletions) on Boot's task executor and hands the result to
 * a loop, so no JDBC runs on a loop thread.
 */
@Slf4j
@RequiredArgsConstructor
public class BackgroundQueries {
    private final Executor executor;
    private final TaskScheduler scheduler;

    /** A failed query is logged and delivers nothing: the caller reserved nothing that would wait for it. */
    public <T> void run(Supplier<T> query, Executor resultLoop, Consumer<T> onResult) {
        submit(query, resultLoop, onResult, e -> log.error("Background query failed or was not started", e));
    }

    /**
     * For a caller that holds state until the answer (character loading): a failed or executor-refused query reaches
     * {@code onFailure} on the result loop, not only the log.
     */
    public <T> void run(
            Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Consumer<RuntimeException> onFailure) {
        submit(query, resultLoop, onResult, e -> deliver(resultLoop, onFailure, e));
    }

    public <T> void runAfter(Duration pause, Supplier<T> query, Executor resultLoop, Consumer<T> onResult) {
        try {
            scheduler.schedule(
                    () -> run(query, resultLoop, onResult),
                    scheduler.getClock().instant().plus(pause));
        } catch (TaskRejectedException e) {
            log.error("Background query not scheduled: the scheduler has stopped", e);
        }
    }

    private <T> void submit(
            Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Consumer<RuntimeException> failed) {
        try {
            executor.execute(() -> {
                final T result;
                try {
                    result = query.get();
                } catch (RuntimeException e) {
                    failed.accept(e);
                    return;
                }
                deliver(resultLoop, onResult, result);
            });
        } catch (RejectedExecutionException e) {
            failed.accept(e);
        }
    }

    /**
     * Reads what memory must follow after a commit. The commit is real and the caller's reservations stay until memory
     * follows it, so a failed read is tried again after the pauses of {@link ScheduledRetry} until it answers.
     */
    public <T> void runUntilAnswered(Supplier<T> query, Executor resultLoop, Consumer<T> onResult) {
        attempt(query, resultLoop, onResult, new ScheduledRetry(scheduler, "Read of the rows a commit needs"));
    }

    private <T> void attempt(Supplier<T> query, Executor resultLoop, Consumer<T> onResult, ScheduledRetry retry) {
        submit(query, resultLoop, onResult, e -> retry.again(() -> attempt(query, resultLoop, onResult, retry), e));
    }

    private static <T> void deliver(Executor loop, Consumer<T> onResult, T result) {
        try {
            loop.execute(() -> onResult.accept(result));
        } catch (RejectedExecutionException e) {
            log.warn("Background query result not delivered: the loop has stopped", e);
        }
    }
}
