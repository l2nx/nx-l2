/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence;

import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Retries one piece of database work on the scheduler after the growing {@link #pauses()}, with no attempt limit: the
 * caller's reservations stay until the database answers.
 */
@Slf4j
public final class ScheduledRetry {
    static final Duration INITIAL_PAUSE = Duration.ofSeconds(1);
    static final double PAUSE_MULTIPLIER = 2;
    // Short: what is tried again often holds characters, who are neither saved nor let in until it is done.
    static final Duration MAX_PAUSE = Duration.ofSeconds(5);

    private final TaskScheduler scheduler;
    private final String work;
    private final BackOffExecution pauses = pauses();

    /** @param work what is tried again, as the log names it */
    public ScheduledRetry(TaskScheduler scheduler, String work) {
        this.scheduler = scheduler;
        this.work = work;
    }

    /** The pauses of one retried piece of work, for a caller that waits on its own timer. */
    public static BackOffExecution pauses() {
        final ExponentialBackOff backOff = new ExponentialBackOff(INITIAL_PAUSE.toMillis(), PAUSE_MULTIPLIER);
        backOff.setMaxInterval(MAX_PAUSE.toMillis());
        return backOff.start();
    }

    /**
     * Runs {@code attempt} after the next pause; a stopped scheduler ends the retries with an error in the log.
     *
     * @param cause {@code null} when the failure was logged where it happened
     * @return {@code false} when the scheduler has stopped
     */
    public boolean again(Runnable attempt, Throwable cause) {
        final Duration pause = Duration.ofMillis(pauses.nextBackOff());
        log.warn("{} is tried again in {}", work, pause, cause);
        try {
            scheduler.schedule(attempt, scheduler.getClock().instant().plus(pause));
            return true;
        } catch (TaskRejectedException e) {
            log.error("{} is not tried again: the scheduler has stopped", work, e);
            return false;
        }
    }
}
