/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;

/**
 * Runs database work that moves no value (reads, read marks, deletions, writes that hold state until they commit) on
 * Boot's task executor and hands the result to a loop, so no JDBC runs on a loop thread.
 */
@Slf4j
@RequiredArgsConstructor
public class BackgroundQueries implements DisposableBean {
    private final Executor executor;
    private final TaskScheduler scheduler;
    // Scheduled write retries not run yet; destroy() reports what is left and gives it up.
    private final Map<ScheduledRetry, PendingWrite> pendingWrites = new ConcurrentHashMap<>();

    /** A failed query is logged and delivers nothing: the caller reserved nothing that would wait for it. */
    public <T> void run(Supplier<T> query, Executor resultLoop, Consumer<T> onResult) {
        submit(query, resultLoop, onResult, e -> log.error("Background query failed or was not started", e));
    }

    /**
     * For a caller that holds state until the answer (character loading): a failed or executor-refused query reaches
     * {@code onFailure} on the result loop, not only the log.
     */
    public <T> void run(Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Consumer<Throwable> onFailure) {
        submit(query, resultLoop, onResult, e -> deliver(resultLoop, onFailure, e));
    }

    public <T> void runAfter(
            Duration pause,
            Supplier<T> query,
            Executor resultLoop,
            Consumer<T> onResult,
            Consumer<Throwable> onFailure) {
        try {
            scheduler.schedule(
                    () -> run(query, resultLoop, onResult, onFailure),
                    scheduler.getClock().instant().plus(pause));
        } catch (TaskRejectedException e) {
            log.error("Background query not scheduled: the scheduler has stopped", e);
        }
    }

    // An Error is caught too: escaping on the executor it would leave whoever waits for the answer waiting for good.
    private <T> void submit(Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Consumer<Throwable> failed) {
        try {
            executor.execute(() -> {
                final T result;
                try {
                    result = query.get();
                } catch (Throwable e) {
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
     * Retries a write per {@link ScheduledRetry} until it commits, while its failure may pass or hide a commit; any
     * other failure is logged and the write given up, so {@code onCommitted} never runs. A commit whose answer was lost
     * is written again, so the write must be idempotent.
     */
    public <T> void runUntilCommitted(String work, Supplier<T> write, Executor resultLoop, Consumer<T> onCommitted) {
        runUntilCommitted(work, write, resultLoop, onCommitted, failure -> {});
    }

    /**
     * As {@link #runUntilCommitted(String, Supplier, Executor, Consumer)}, for a caller that holds state until the
     * write commits: a write given up (a failure not retried, a stopped scheduler, the server stopping before a retry)
     * reaches {@code onRefused} on the result loop, with the failure that ended it.
     */
    public <T> void runUntilCommitted(
            String work,
            Supplier<T> write,
            Executor resultLoop,
            Consumer<T> onCommitted,
            Consumer<Throwable> onRefused) {
        attemptWrite(work, write, resultLoop, onCommitted, onRefused, new ScheduledRetry(scheduler, work));
    }

    /**
     * The database may answer the next attempt: it timed out, lost the connection or was down, or a transaction's begin
     * or commit failed, which may hide a commit. A constraint refusal, bad SQL or a bug fails the same way again.
     */
    private static boolean isRetried(Throwable failure) {
        return (failure instanceof TransientDataAccessException
                        || failure instanceof RecoverableDataAccessException
                        || failure instanceof DataAccessResourceFailureException
                        || failure instanceof TransactionSystemException
                        || failure instanceof CannotCreateTransactionException)
                && !isConstraintViolation(failure);
    }

    // A deferred constraint fails at commit, wrapped as a transaction failure: SQLState class 23 fails again every
    // time.
    private static boolean isConstraintViolation(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if ((cause instanceof SQLException sql)
                    && (sql.getSQLState() != null)
                    && sql.getSQLState().startsWith("23")) {
                return true;
            }
        }

        return false;
    }

    private <T> void attemptWrite(
            String work,
            Supplier<T> write,
            Executor resultLoop,
            Consumer<T> onCommitted,
            Consumer<Throwable> onRefused,
            ScheduledRetry retry) {
        submit(write, resultLoop, onCommitted, e -> {
            if (!isRetried(e)) {
                log.error("{} failed and is not tried again", work, e);
                deliver(resultLoop, onRefused, e);
                return;
            }
            pendingWrites.put(
                    retry,
                    PendingWrite.builder()
                            .work(work)
                            .giveUp(() -> deliver(resultLoop, onRefused, e))
                            .build());
            final boolean scheduled = retry.again(
                    () -> {
                        // Absent once destroy() gave the write up: it is not written after that.
                        if (pendingWrites.remove(retry) != null) {
                            attemptWrite(work, write, resultLoop, onCommitted, onRefused, retry);
                        }
                    },
                    e);
            if (!scheduled && (pendingWrites.remove(retry) != null)) {
                deliver(resultLoop, onRefused, e);
            }
        });
    }

    @Override
    public void destroy() {
        for (ScheduledRetry retry : pendingWrites.keySet()) {
            final PendingWrite pending = pendingWrites.remove(retry);
            if (pending != null) {
                log.error("{} is lost: the server stopped before it was tried again", pending.work());
                pending.giveUp().run();
            }
        }
    }

    @Builder(toBuilder = true)
    private record PendingWrite(String work, Runnable giveUp) {}

    private static <T> void deliver(Executor loop, Consumer<T> onResult, T result) {
        try {
            loop.execute(() -> onResult.accept(result));
        } catch (RejectedExecutionException e) {
            log.warn("Background query result not delivered: the loop has stopped", e);
        }
    }
}
