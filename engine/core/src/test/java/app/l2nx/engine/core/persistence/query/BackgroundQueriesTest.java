/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;

class BackgroundQueriesTest {
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<String> delivered = new ArrayList<>();

    @BeforeEach
    void stopTheClock() {
        when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    @Nested
    class Run {
        @Test
        void run_shouldDeliverTheResultOnTheResultLoop() {
            final List<Runnable> loop = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);

            queries.run(() -> "rows", loop::add, delivered::add);

            assertThat(delivered).isEmpty();
            loop.forEach(Runnable::run);
            assertThat(delivered).containsExactly("rows");
        }

        @Test
        void run_shouldDeliverNothingAndNotRetry_whenTheQueryFails() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);

            queries.<String>run(
                    () -> {
                        throw new IllegalStateException("database down");
                    },
                    Runnable::run,
                    delivered::add);

            assertThat(delivered).isEmpty();
            verify(scheduler, never()).schedule(any(Runnable.class), any(Instant.class));
        }

        @Test
        void run_shouldDeliverTheFailureOnTheResultLoop_whenTheQueryFails() {
            final List<Runnable> loop = new ArrayList<>();
            final List<Throwable> failures = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final IllegalStateException failure = new IllegalStateException("database down");

            queries.<String>run(
                    () -> {
                        throw failure;
                    },
                    loop::add,
                    delivered::add,
                    failures::add);

            assertThat(failures).as("not before the loop runs it").isEmpty();
            loop.forEach(Runnable::run);
            assertThat(failures).containsExactly(failure);
            assertThat(delivered).isEmpty();
        }

        /** Whoever holds something until the answer would hold it for good. */
        @Test
        void run_shouldDeliverTheFailure_whenTheQueryEndsWithAnError() {
            final List<Throwable> failures = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final Error error = new StackOverflowError();

            queries.<String>run(
                    () -> {
                        throw error;
                    },
                    Runnable::run,
                    delivered::add,
                    failures::add);

            assertThat(failures).containsExactly(error);
            assertThat(delivered).isEmpty();
        }

        @Test
        void run_shouldDeliverTheRefusalOnTheResultLoop_whenTheExecutorRejectsTheQuery() {
            final List<Throwable> failures = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(
                    task -> {
                        throw new RejectedExecutionException("full");
                    },
                    scheduler);

            queries.run(() -> "rows", Runnable::run, delivered::add, failures::add);

            assertThat(failures).singleElement().isInstanceOf(RejectedExecutionException.class);
            assertThat(delivered).isEmpty();
        }

        @Test
        void run_shouldDeliverTheResultAndNoFailure_whenTheQueryAnswers() {
            final List<Throwable> failures = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);

            queries.run(() -> "rows", Runnable::run, delivered::add, failures::add);

            assertThat(delivered).containsExactly("rows");
            assertThat(failures).isEmpty();
        }
    }

    @Nested
    class RunAfter {
        @Test
        void runAfter_shouldRunTheQueryAfterThePause() {
            final List<Throwable> failures = new ArrayList<>();
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);

            queries.runAfter(Duration.ofSeconds(5), () -> "rows", Runnable::run, delivered::add, failures::add);
            assertThat(delivered).isEmpty();
            final ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
            final ArgumentCaptor<Instant> start = ArgumentCaptor.forClass(Instant.class);
            verify(scheduler).schedule(task.capture(), start.capture());
            task.getValue().run();

            assertThat(start.getValue()).isEqualTo(Instant.EPOCH.plus(Duration.ofSeconds(5)));
            assertThat(delivered).containsExactly("rows");
            assertThat(failures).isEmpty();
        }
    }

    @Nested
    class RunUntilAnswered {
        @Test
        void runUntilAnswered_shouldReadAgainAfterEachPause_untilTheReadAnswers() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final AtomicInteger reads = new AtomicInteger();

            queries.runUntilAnswered(
                    () -> {
                        if (reads.incrementAndGet() < 5) {
                            throw new IllegalStateException("database down");
                        }
                        return "rows";
                    },
                    Runnable::run,
                    delivered::add);
            final List<Instant> starts = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                assertThat(delivered).isEmpty();
                final ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
                final ArgumentCaptor<Instant> start = ArgumentCaptor.forClass(Instant.class);
                verify(scheduler, times(i + 1)).schedule(task.capture(), start.capture());
                starts.add(start.getValue());
                task.getValue().run();
            }

            assertThat(delivered).containsExactly("rows");
            assertThat(starts)
                    .containsExactly(
                            Instant.EPOCH.plus(Duration.ofSeconds(1)),
                            Instant.EPOCH.plus(Duration.ofSeconds(2)),
                            Instant.EPOCH.plus(Duration.ofSeconds(4)),
                            Instant.EPOCH.plus(Duration.ofSeconds(5)));
        }

        @Test
        void runUntilAnswered_shouldReadAgain_whenTheExecutorRejectedTheRead() {
            final AtomicInteger offered = new AtomicInteger();
            final BackgroundQueries queries = new BackgroundQueries(
                    task -> {
                        if (offered.incrementAndGet() == 1) {
                            throw new RejectedExecutionException("full");
                        }
                        task.run();
                    },
                    scheduler);

            queries.runUntilAnswered(() -> "rows", Runnable::run, delivered::add);
            final ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).schedule(task.capture(), any(Instant.class));
            task.getValue().run();

            assertThat(delivered).containsExactly("rows");
        }
    }

    @Nested
    class RunUntilCommitted {
        private final RecordedLogs logs = RecordedLogs.of(BackgroundQueries.class);
        private final String work = "Store of punishment " + UUID.randomUUID();

        @AfterEach
        void releaseTheLog() {
            logs.close();
        }

        @Test
        void runUntilCommitted_shouldWriteAgainOnTheSchedulerAfterEachPause_untilTheWriteCommits() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final AtomicInteger writes = new AtomicInteger();

            queries.runUntilCommitted(
                    work,
                    () -> {
                        if (writes.incrementAndGet() < 3) {
                            throw new QueryTimeoutException("database down");
                        }
                        return "committed";
                    },
                    Runnable::run,
                    delivered::add);
            final List<Instant> starts = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                assertThat(delivered).isEmpty();
                final ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
                final ArgumentCaptor<Instant> start = ArgumentCaptor.forClass(Instant.class);
                verify(scheduler, times(i + 1)).schedule(task.capture(), start.capture());
                starts.add(start.getValue());
                task.getValue().run();
            }

            assertThat(delivered).containsExactly("committed");
            assertThat(starts)
                    .containsExactly(
                            Instant.EPOCH.plus(Duration.ofSeconds(1)), Instant.EPOCH.plus(Duration.ofSeconds(2)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("retriedFailures")
        void runUntilCommitted_shouldWriteAgainAfterAPause_whenTheFailureMayPassOrHideACommit(
                RuntimeException failure) {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final List<Throwable> refusals = new ArrayList<>();
            final AtomicInteger writes = new AtomicInteger();

            queries.runUntilCommitted(
                    work,
                    () -> {
                        if (writes.incrementAndGet() == 1) {
                            throw failure;
                        }
                        return "committed";
                    },
                    Runnable::run,
                    delivered::add,
                    refusals::add);
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).schedule(retry.capture(), any(Instant.class));
            retry.getValue().run();

            assertThat(delivered).containsExactly("committed");
            assertThat(refusals).isEmpty();
        }

        static Stream<Named<RuntimeException>> retriedFailures() {
            final IllegalStateException io =
                    new IllegalStateException("An I/O error occurred while sending to the backend");
            return Stream.of(
                    Named.of("query timeout", new QueryTimeoutException("statement timeout")),
                    Named.of("transient resource", new TransientDataAccessResourceException("pool exhausted")),
                    Named.of("recoverable", new RecoverableDataAccessException("connection reset")),
                    Named.of("database down", new DataAccessResourceFailureException("connection refused")),
                    Named.of("no connection", new CannotGetJdbcConnectionException("connection is not available")),
                    Named.of("commit lost", new TransactionSystemException("JDBC commit failed", io)),
                    Named.of("begin lost", new CannotCreateTransactionException("could not open JDBC connection", io)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedFailures")
        void runUntilCommitted_shouldLogAnErrorAndRefuseOnceOnTheResultLoop_whenTheFailureIsNotRetried(
                RuntimeException failure) {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final List<Runnable> loop = new ArrayList<>();
            final List<Throwable> refusals = new ArrayList<>();

            queries.<String>runUntilCommitted(
                    work,
                    () -> {
                        throw failure;
                    },
                    loop::add,
                    delivered::add,
                    refusals::add);
            assertThat(refusals).as("not before the loop runs it").isEmpty();
            loop.forEach(Runnable::run);

            assertThat(refusals).containsExactly(failure);
            assertThat(delivered).isEmpty();
            verify(scheduler, never()).schedule(any(Runnable.class), any(Instant.class));
            assertThat(logs.events())
                    .filteredOn(event -> event.getFormattedMessage().contains(work))
                    .singleElement()
                    .satisfies(event -> {
                        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
                        assertThat(event.getThrowableProxy().getClassName())
                                .isEqualTo(failure.getClass().getName());
                    });
        }

        static Stream<Named<RuntimeException>> refusedFailures() {
            return Stream.of(
                    Named.of("constraint", new DataIntegrityViolationException("violates foreign key constraint")),
                    Named.of(
                            "bad SQL",
                            new BadSqlGrammarException("insert", "INSERT", new SQLException("syntax error"))),
                    Named.of("bug", new IllegalStateException("no handle")),
                    Named.of(
                            "deferred constraint at commit",
                            new TransactionSystemException(
                                    "commit failed", new SQLException("duplicate key value", "23505"))),
                    Named.of("executor stopped", new RejectedExecutionException("shut down")));
        }

        @Test
        void runUntilCommitted_shouldRefuse_whenTheSchedulerHasStopped() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final List<Throwable> refusals = new ArrayList<>();
            final QueryTimeoutException failure = new QueryTimeoutException("database down");
            doThrow(new TaskRejectedException("stopped"))
                    .when(scheduler)
                    .schedule(any(Runnable.class), any(Instant.class));

            queries.<String>runUntilCommitted(
                    work,
                    () -> {
                        throw failure;
                    },
                    Runnable::run,
                    delivered::add,
                    refusals::add);

            assertThat(refusals).containsExactly(failure);
            assertThat(delivered).isEmpty();
        }

        @Test
        void destroy_shouldLogAnErrorForTheWrite_refuseIt_andNotWriteAgain_whenItsRetryHasNotRun() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            final List<Throwable> refusals = new ArrayList<>();
            final AtomicInteger writes = new AtomicInteger();
            final QueryTimeoutException failure = new QueryTimeoutException("database down");
            queries.<String>runUntilCommitted(
                    work,
                    () -> {
                        writes.incrementAndGet();
                        throw failure;
                    },
                    Runnable::run,
                    delivered::add,
                    refusals::add);
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).schedule(retry.capture(), any(Instant.class));

            queries.destroy();
            retry.getValue().run();

            assertThat(writes)
                    .as("the retry the shutdown reported runs no write")
                    .hasValue(1);
            assertThat(refusals).containsExactly(failure);
            assertThat(logs.events())
                    .filteredOn(event -> event.getFormattedMessage().contains(work))
                    .extracting(ILoggingEvent::getLevel)
                    .containsExactly(Level.ERROR);
        }

        @Test
        void destroy_shouldLogNothing_whenEveryWriteCommitted() {
            final BackgroundQueries queries = new BackgroundQueries(Runnable::run, scheduler);
            queries.runUntilCommitted(work, () -> "committed", Runnable::run, delivered::add);

            queries.destroy();

            assertThat(logs.events())
                    .filteredOn(event -> event.getFormattedMessage().contains(work))
                    .isEmpty();
        }
    }
}
