/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.TaskScheduler;

/**
 * Runs database work that moves no value (reads, read marks, deletions, writes that hold state until they commit) on
 * Boot's task executor and hands the result to a loop, so no JDBC runs on a loop thread.
 */
@Slf4j
@RequiredArgsConstructor
public class BackgroundQueries implements DisposableBean {
    private final Executor executor;
    private final TaskScheduler scheduler;
    // Scheduled write retries not run yet, with the work each writes; destroy() reports what is left.
    private final Map<ScheduledRetry, String> pendingWrites = new ConcurrentHashMap<>();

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

    /**
     * Retries a failed write per {@link ScheduledRetry} until it commits; a constraint refusal is logged, not retried,
     * and {@code onCommitted} never runs. A commit whose answer was lost is written again, so the write must be
     * idempotent.
     */
    public <T> void runUntilCommitted(String work, Supplier<T> write, Executor resultLoop, Consumer<T> onCommitted) {
        attemptWrite(work, write, resultLoop, onCommitted, new ScheduledRetry(scheduler, work));
    }

    private <T> void attemptWrite(
            String work, Supplier<T> write, Executor resultLoop, Consumer<T> onCommitted, ScheduledRetry retry) {
        submit(write, resultLoop, onCommitted, e -> {
            if (e instanceof DataIntegrityViolationException) {
                log.error("{} is refused by the database and not tried again", work, e);
                return;
            }
            pendingWrites.put(retry, work);
            final boolean scheduled = retry.again(
                    () -> {
                        // Absent once destroy() reported the write as lost: it is not written after that.
                        if (pendingWrites.remove(retry) != null) {
                            attemptWrite(work, write, resultLoop, onCommitted, retry);
                        }
                    },
                    e);
            if (!scheduled) {
                pendingWrites.remove(retry);
            }
        });
    }

    @Override
    public void destroy() {
        for (ScheduledRetry retry : pendingWrites.keySet()) {
            final String work = pendingWrites.remove(retry);
            if (work != null) {
                log.error("{} is lost: the server stopped before it was tried again", work);
            }
        }
    }

    private static <T> void deliver(Executor loop, Consumer<T> onResult, T result) {
        try {
            loop.execute(() -> onResult.accept(result));
        } catch (RejectedExecutionException e) {
            log.warn("Background query result not delivered: the loop has stopped", e);
        }
    }
}
