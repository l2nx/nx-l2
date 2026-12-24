/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.network.channel.outbound.TestHandoffs;
import app.l2nx.network.test.RecordingExecutor;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.util.concurrent.EventExecutor;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LoopThreadTest {
    private static final ThreadFailureHandler UNEXPECTED = (thread, failure) -> {
        throw new AssertionError("Unexpected death of " + thread.getName(), failure);
    };

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final SystemGameClock clock = new SystemGameClock(Clock.systemUTC());

    @Nested
    class Wake {
        @Test
        void offer_shouldWakeAParkedThreadAtMostOncePerPark() throws Exception {
            final Loop loop = TestLoops.loop("wake", clock, registry);
            final LoopThread thread = new LoopThread("l2nx-loop-test-wake", loop, registry, UNEXPECTED);
            thread.start();
            try {
                awaitSleeping(thread);
                final CountDownLatch done = new CountDownLatch(3_000);
                try (ExecutorService producers = Executors.newFixedThreadPool(3)) {
                    for (int p = 0; p < 3; p++) {
                        producers.submit(() -> {
                            for (int i = 0; i < 1_000; i++) {
                                loop.offer(l -> done.countDown());
                            }
                        });
                    }
                }

                assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                thread.requestStop();
                thread.join();
            }

            final double actual = registry.get("l2nx.engine.loop.wakeups")
                    .tag("thread", "l2nx-loop-test-wake")
                    .counter()
                    .count();
            assertThat(actual).isLessThanOrEqualTo(thread.getSleeps());
        }
    }

    @Nested
    class Constructor {
        @Test
        void constructor_shouldThrowAndRegisterNoMeter_whenTheLoopIsAlreadyPinned() {
            final Loop loop = TestLoops.loop("pinned", clock, registry);
            final LoopThread first = new LoopThread("l2nx-loop-test-first", loop, registry, UNEXPECTED);

            assertThatIllegalStateException()
                    .isThrownBy(() -> new LoopThread("l2nx-loop-test-second", loop, registry, UNEXPECTED));
            assertThat(registry.find("l2nx.engine.loop.wakeups")
                            .tag("thread", "l2nx-loop-test-second")
                            .counter())
                    .isNull();
            first.close();
        }
    }

    @Nested
    class Park {
        @Test
        void thread_shouldParkUntilTheNextDeadline() throws Exception {
            final Loop loop = TestLoops.loop("deadline", clock, registry);
            final LoopThread thread = new LoopThread("l2nx-loop-test-deadline", loop, registry, UNEXPECTED);
            final CountDownLatch fired = new CountDownLatch(1);
            thread.start();
            try {
                loop.offer(l -> l.timers(TimeBase.GAME)
                        .schedule(
                                l.getPassTime() + 20,
                                TimerSpec.builder()
                                        .handler((x, entry) -> fired.countDown())
                                        .build()));

                assertThat(fired.await(2, TimeUnit.SECONDS)).isTrue();
                assertThat(loop.getPass()).isLessThanOrEqualTo(3);
            } finally {
                thread.requestStop();
                thread.join();
            }
        }

        // The clock stops 1 ms after the first pass, inside pass-min: only a timer pass ignoring pass-min can run.
        @Test
        void thread_shouldRunADueTimerBeforePassMinElapses() throws Exception {
            final ManualGameClock manual = TestLoops.clock();
            final Loop loop = TestLoops.loop("pass-min", manual, registry);
            final LoopThread thread = new LoopThread("l2nx-loop-test-pass-min", loop, registry, UNEXPECTED);
            final CountDownLatch armed = new CountDownLatch(1);
            final CountDownLatch fired = new CountDownLatch(1);
            thread.start();
            try {
                loop.offer(l -> {
                    l.timers(TimeBase.GAME)
                            .schedule(
                                    l.getPassTime() + 1,
                                    TimerSpec.builder()
                                            .handler((x, entry) -> fired.countDown())
                                            .build());
                    armed.countDown();
                });
                assertThat(armed.await(2, TimeUnit.SECONDS)).isTrue();

                manual.advance(Duration.ofMillis(1));

                assertThat(fired.await(2, TimeUnit.SECONDS)).isTrue();
                assertThat(loop.getPass()).isEqualTo(2);
            } finally {
                thread.requestStop();
                thread.join();
            }
        }
    }

    @Nested
    class Interrupt {
        @Test
        void interrupt_shouldBeClearedBeforeTheNextPass_whenAPassLeavesItSet() throws Exception {
            final Loop loop = TestLoops.loop("interrupt", clock, registry);
            final LoopThread thread = new LoopThread("l2nx-loop-test-interrupt", loop, registry, UNEXPECTED);
            final CountDownLatch interrupted = new CountDownLatch(1);
            final CompletableFuture<Boolean> stillInterrupted = new CompletableFuture<>();
            thread.start();
            try {
                loop.offer(l -> {
                    Thread.currentThread().interrupt();
                    interrupted.countDown();
                });
                assertThat(interrupted.await(2, TimeUnit.SECONDS)).isTrue();

                loop.offer(l -> stillInterrupted.complete(Thread.currentThread().isInterrupted()));

                assertThat(stillInterrupted.get(2, TimeUnit.SECONDS)).isFalse();
            } finally {
                thread.requestStop();
                thread.join();
            }
        }
    }

    @Nested
    class Start {
        @Test
        void thread_shouldBeADaemon_whenCreatedByANonDaemonThread() throws Exception {
            final CompletableFuture<LoopThread> created = new CompletableFuture<>();
            Thread.ofPlatform()
                    .daemon(false)
                    .start(() -> created.complete(new LoopThread(
                            "l2nx-loop-test-daemon", TestLoops.loop("daemon", clock, registry), registry, UNEXPECTED)))
                    .join();

            assertThat(created.get(2, TimeUnit.SECONDS).getThread().isDaemon()).isTrue();
        }

        @Test
        void thread_shouldGoBeforeTheOthers_andNotHandThatOnToItsWaker() throws Exception {
            final Loop loop = TestLoops.loop("priority", clock, registry);
            final LoopThread thread = new LoopThread("l2nx-loop-test-priority", loop, registry, UNEXPECTED);
            final CompletableFuture<Integer> ofTheWaker = new CompletableFuture<>();
            final EventExecutor eventLoop = mock(EventExecutor.class);
            doAnswer(_ -> ofTheWaker.complete(Thread.currentThread().getPriority()))
                    .when(eventLoop)
                    .execute(any());
            loop.offer(l -> TestHandoffs.defer(l.networkHandoff().outbound(), eventLoop));

            thread.start();
            try {
                assertThat(ofTheWaker.get(2, TimeUnit.SECONDS)).isEqualTo(Thread.NORM_PRIORITY);
                assertThat(thread.getThread().getPriority()).isEqualTo(Thread.MAX_PRIORITY);
            } finally {
                thread.requestStop();
                thread.join();
            }
        }
    }

    @Nested
    class RequestStop {
        @Test
        void requestStop_shouldEndAnIdleThreadAndShutItsLoopDown() throws Exception {
            final Loop loop = TestLoops.loop("stop", clock, registry);
            final CountDownLatch hook = new CountDownLatch(1);
            loop.addShutdownHook(l -> hook.countDown());
            final LoopThread thread = new LoopThread("l2nx-loop-test-stop", loop, registry, UNEXPECTED);
            thread.start();
            awaitSleeping(thread);

            thread.requestStop();
            thread.join();

            assertThat(thread.getThread().isAlive()).isFalse();
            assertThat(hook.getCount()).isZero();
            assertThat(loop.offer(l -> {})).isFalse();
        }

        @Test
        void requestStop_shouldWakeTheEventLoopsOfTheLastPass_beforeAShutdownHookSends() throws Exception {
            final RecordingExecutor eventLoop = new RecordingExecutor();
            final Loop loop = TestLoops.loop("last-pass", clock, registry);
            final List<Integer> wokenBeforeTheHook = new ArrayList<>();
            loop.addShutdownHook(l -> wokenBeforeTheHook.add(eventLoop.immediate()));
            final LoopThread thread = new LoopThread("l2nx-loop-test-last-pass", loop, registry, UNEXPECTED);
            loop.offer(l -> {
                TestHandoffs.defer(l.networkHandoff().outbound(), eventLoop);
                thread.requestStop();
                // The thread dies with it set, and an interrupted close would drop the wake-up.
                Thread.currentThread().interrupt();
            });

            thread.start();
            thread.join();

            assertThat(wokenBeforeTheHook).containsExactly(1);
        }
    }

    @Nested
    class Death {
        @Test
        void errorInAPass_shouldStopTheLoopAndReportTheFailure() throws Exception {
            final CompletableFuture<Throwable> reported = new CompletableFuture<>();
            final Loop loop = TestLoops.loop("death", clock, registry);
            final CountDownLatch hook = new CountDownLatch(1);
            loop.addShutdownHook(l -> hook.countDown());
            final LoopThread thread = new LoopThread(
                    "l2nx-loop-test-death", loop, registry, (dead, failure) -> reported.complete(failure));
            thread.start();

            loop.offer(l -> {
                throw new AssertionError("broken invariant");
            });
            thread.join();

            assertThat(reported.getNow(null)).isInstanceOf(AssertionError.class).hasMessage("broken invariant");
            assertThat(hook.getCount()).isZero();
            assertThat(loop.offer(l -> {})).isFalse();
        }
    }

    private static void awaitSleeping(LoopThread thread) throws InterruptedException {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!thread.isSleeping()) {
            assertThat(System.nanoTime()).isLessThan(deadline);
            Thread.sleep(1);
        }
    }
}
