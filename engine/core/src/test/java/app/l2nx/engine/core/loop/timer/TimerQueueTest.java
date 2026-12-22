/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

// Handlers ignore the loop argument, so the tests pass null.
class TimerQueueTest {
    private final List<Throwable> failures = new ArrayList<>();
    private final TimerQueue queue = new TimerQueue((phase, source, failure) -> failures.add(failure));
    private final RecordingTimerHandler handler = new RecordingTimerHandler();

    private int run(long now) {
        return run(now, Integer.MAX_VALUE, Long.MIN_VALUE);
    }

    private int run(long now, int cap, long lateBefore) {
        final int[] fired = new int[1];
        return queue.runDue(null, now, now, lateBefore, _ -> ++fired[0] >= cap);
    }

    @Nested
    class Rearm {
        @Test
        void rearm_shouldFireInTheSameRunInOrderWithTheOthers_whenTheDeadlineIsDue() {
            final TimerHandler ticking = (loop, entry) -> {
                handler.fired.add("tick@" + entry.getDeadline());
                queue.rearm(entry, entry.getDeadline() + 10);
            };
            queue.schedule(10, TimerSpec.builder().handler(ticking).build());
            queue.schedule(15, handler.spec(1));
            queue.schedule(20, handler.spec(2));

            run(25);

            assertThat(handler.fired).containsExactly("tick@10", "1@15", "tick@20", "2@20");
            assertThat(queue.nextDeadline()).isEqualTo(30);
        }

        @Test
        void rearm_shouldReject_whenTheDeadlineIsNotLaterOrTheEntryIsNotFiring() {
            final TimerHandler stuck = (loop, entry) -> queue.rearm(entry, entry.getDeadline());
            queue.schedule(10, TimerSpec.builder().handler(stuck).build());
            final TimerEntry pending = queue.schedule(20, handler.spec(1));

            run(10);

            assertThat(failures).singleElement().isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> queue.rearm(pending, 30)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RunDue {
        @Test
        void runDue_shouldFireInDeadlineThenSequenceOrder() {
            queue.schedule(10, handler.spec(1));
            queue.schedule(10, handler.spec(2));
            queue.schedule(5, handler.spec(3));
            queue.schedule(11, handler.spec(4));

            assertThat(run(10)).isEqualTo(3);
            assertThat(handler.fired).containsExactly("3@5", "1@10", "2@10");

            assertThat(run(11)).isEqualTo(1);
            assertThat(handler.fired).endsWith("4@11");
        }

        @Test
        void runDue_shouldDropEntriesThatAreNoLongerCurrent() {
            queue.schedule(10, handler.spec(1));
            handler.callOff(1);
            queue.schedule(10, handler.spec(2));

            assertThat(run(10)).isEqualTo(1);
            assertThat(handler.fired).containsExactly("2@10");
            assertThat(queue.size()).isZero();
        }

        @Test
        void runDue_shouldStopAtTheBudgetAndKeepTheRestInOrder() {
            for (int i = 1; i <= 5; i++) {
                queue.schedule(i, handler.spec(i));
            }
            queue.schedule(100, handler.spec(6));

            assertThat(run(100, 2, 95)).isEqualTo(2);
            assertThat(handler.fired).containsExactly("1@1", "2@2");
            assertThat(queue.takeOverdue()).isEqualTo(2);
            assertThat(queue.nextDeadline()).isEqualTo(3);

            assertThat(run(101, 2, 96)).isEqualTo(2);
            assertThat(run(102, 2, 97)).isEqualTo(2);
            assertThat(queue.takeOverdue())
                    .as("of the last two runs; the timer at 100 is on time")
                    .isEqualTo(3);
            assertThat(handler.fired).containsExactly("1@1", "2@2", "3@3", "4@4", "5@5", "6@100");
        }

        @Test
        void runDue_shouldNotCountCancelledOrStaleEntriesAgainstTheBudget() {
            final TimerEntry cancelled = queue.schedule(1, handler.spec(1));
            handler.callOff(2);
            queue.schedule(2, handler.spec(2));
            queue.schedule(3, handler.spec(3));
            queue.cancel(cancelled);

            assertThat(run(100, 1, 95)).isEqualTo(1);
            assertThat(handler.fired).containsExactly("3@3");
        }

        @ParameterizedTest(name = "handler delay {0}")
        @ValueSource(longs = {0, -5})
        void runDue_shouldArmAnEntryScheduledByAHandlerAfterTheRun_whenItsDeadlineIsDue(long delay) {
            final TimerHandler rescheduling =
                    (loop, entry) -> queue.schedule(entry.getDeadline() + delay, handler.spec(2));
            queue.schedule(10, TimerSpec.builder().handler(rescheduling).build());

            assertThat(run(10)).isEqualTo(1);
            assertThat(handler.fired).isEmpty();
            assertThat(queue.nextDeadline()).isEqualTo(11);

            run(11);
            assertThat(handler.fired).containsExactly("2@11");
        }

        @Test
        void schedule_shouldReturnTheEffectiveDeadline_whenArmedDuringARun() {
            final List<Long> actual = new ArrayList<>();
            final TimerHandler rescheduling = (loop, entry) -> actual.add(
                    queue.schedule(entry.getDeadline(), handler.spec(2)).getDeadline());
            queue.schedule(10, TimerSpec.builder().handler(rescheduling).build());

            run(10);

            assertThat(actual).containsExactly(11L);
        }

        @Test
        void runDue_shouldFireTheEntriesBehindARearmingHandler_whenTheBudgetIsSpent() {
            final TimerHandler stuck = (loop, entry) -> queue.schedule(entry.getDeadline(), entry.getSpec());
            queue.schedule(1, TimerSpec.builder().handler(stuck).build());
            queue.schedule(2, handler.spec(2));

            run(100, 1, 95);
            run(101, 1, 96);

            assertThat(handler.fired).containsExactly("2@2");
        }

        @Test
        void runDue_shouldKeepAPastDeadline_whenScheduledOutsideARun() {
            run(100);

            queue.schedule(40, handler.spec(1));

            assertThat(queue.nextDeadline()).isEqualTo(40);
        }

        @Test
        void runDue_shouldFireALateScheduleAtTheNextRunAndCountItOverdue() {
            run(100);
            queue.schedule(50, handler.spec(1));

            assertThat(queue.nextDeadline()).isEqualTo(50);
            assertThat(run(105, 4096, 100)).isEqualTo(1);
            assertThat(queue.takeOverdue()).isEqualTo(1);
        }

        @Test
        void runDue_shouldFireNothingEarly_whenTheClockWentBack() {
            queue.schedule(200, handler.spec(1));
            run(150);

            assertThat(run(50)).isZero();
            assertThat(run(200)).isEqualTo(1);
            assertThat(handler.fired).containsExactly("1@200");
        }

        @Test
        void runDue_shouldIsolateAFailingHandler() {
            queue.schedule(
                    1,
                    TimerSpec.builder()
                            .handler((loop, entry) -> {
                                throw new IllegalStateException("broken");
                            })
                            .build());
            queue.schedule(2, handler.spec(2));

            assertThat(run(2)).isEqualTo(2);
            assertThat(failures)
                    .singleElement()
                    .extracting(Throwable::getMessage)
                    .isEqualTo("broken");
            assertThat(handler.fired).containsExactly("2@2");
        }
    }

    @Nested
    class FixedRate {
        @Test
        void runDue_shouldCarryTheRemainder_whenAPassIsLateByLessThanAPeriod() {
            queue.schedule(333, handler.periodic(1, 333));

            run(340);
            run(666);
            run(1_000);

            assertThat(handler.fired).containsExactly("1@333", "1@666", "1@999");
        }

        @Test
        void runDue_shouldSkipMissedRunsAndKeepThePhase_whenAPassIsLateBySeveralPeriods() {
            queue.schedule(100, handler.periodic(1, 100));

            assertThat(run(450)).isEqualTo(1);
            assertThat(handler.fired).containsExactly("1@100");
            assertThat(queue.nextDeadline()).isEqualTo(500);
        }

        @Test
        void runDue_shouldStopAFixedRateEntry_whenItsHandlerCancelsIt() {
            final List<Boolean> actual = new ArrayList<>();
            queue.schedule(
                    10,
                    TimerSpec.builder()
                            .handler((loop, entry) -> actual.add(queue.cancel(entry)))
                            .period(10)
                            .build());

            run(10);
            run(20);

            assertThat(actual).containsExactly(true);
            assertThat(queue.size()).isZero();
        }

        @Test
        void runDue_shouldStopAFixedRateEntry_whenItIsNoLongerCurrent() {
            queue.schedule(10, handler.periodic(1, 10));
            run(10);
            handler.callOff(1);

            run(20);

            assertThat(handler.fired).containsExactly("1@10");
            assertThat(queue.size()).isZero();
        }
    }

    @Nested
    class NextFixedRateDeadline {
        @ParameterizedTest(name = "deadline {0}, period {1}, now {2} -> {3}")
        @CsvSource({
            "100, 100, 100, 200",
            "100, 100, 199, 200",
            "100, 100, 200, 300",
            "100, 100, 450, 500",
            "333, 333, 340, 666"
        })
        void nextFixedRateDeadline_shouldBeTheFirstGridPointAfterNow(
                long deadline, long period, long now, long expected) {
            assertThat(TimerQueue.nextFixedRateDeadline(deadline, period, now)).isEqualTo(expected);
        }
    }

    @Nested
    class Cancel {
        @Test
        void cancel_shouldReturnTrueOnceAndSkipTheEntry() {
            final TimerEntry entry = queue.schedule(10, handler.spec(1));
            queue.schedule(20, handler.spec(2));

            assertThat(queue.cancel(entry)).isTrue();
            assertThat(queue.cancel(entry)).isFalse();
            assertThat(queue.size()).isEqualTo(1);
            assertThat(queue.nextDeadline()).isEqualTo(20);

            run(20);
            assertThat(handler.fired).containsExactly("2@20");
        }

        @Test
        void cancel_shouldLetGoOfTheHandler() {
            final TimerEntry entry = queue.schedule(20, handler.spec(2));

            queue.cancel(entry);

            assertThat(entry.getSpec().handler()).isNotSameAs(handler);
        }

        @Test
        void cancel_shouldThrow_whenTheEntryBelongsToAnotherQueue() {
            final TimerQueue other = new TimerQueue((phase, source, failure) -> failures.add(failure));
            final TimerEntry entry = other.schedule(10, handler.spec(1));

            assertThatIllegalArgumentException().isThrownBy(() -> queue.cancel(entry));
            assertThat(other.size()).isEqualTo(1);
        }

        @Test
        void cancel_shouldReturnFalse_whenTheEntryAlreadyFired() {
            final TimerEntry entry = queue.schedule(10, handler.spec(1));
            run(10);

            assertThat(queue.cancel(entry)).isFalse();
        }

        @Test
        void cancel_shouldKeepTheOrderOfTheOthers_whenTheLastEntryIsEarlierThanTheParentOfTheHole() {
            // As a heap: 1 over 100 and 2, 100 over 101 and 102, 2 over 3 and 4.
            final long[] deadlines = {1, 100, 2, 101, 102, 3, 4};
            final List<TimerEntry> entries = new ArrayList<>();
            for (long deadline : deadlines) {
                entries.add(queue.schedule(deadline, handler.spec(0)));
            }

            queue.cancel(entries.get(3));
            run(200);

            assertThat(handler.fired).containsExactly("0@1", "0@2", "0@3", "0@4", "0@100", "0@102");
        }

        @Test
        void cancel_shouldStopANeighbourDueInTheSameRun_whenAHandlerCancelsIt() {
            final TimerEntry[] neighbour = new TimerEntry[1];
            queue.schedule(
                    10,
                    TimerSpec.builder()
                            .handler((loop, entry) -> {
                                queue.cancel(neighbour[0]);
                                queue.schedule(10, handler.spec(2));
                            })
                            .build());
            neighbour[0] = queue.schedule(10, handler.spec(1));

            run(10);
            run(11);

            assertThat(handler.fired).containsExactly("2@11");
        }
    }

    @Nested
    class NextDeadline {
        @Test
        void nextDeadline_shouldBeMaxValue_whenNothingIsPending() {
            assertThat(queue.nextDeadline()).isEqualTo(Long.MAX_VALUE);
        }

        @Test
        void nextDeadline_shouldBeTheRealDeadline_whenTheTimerIsMinutesAhead() {
            queue.schedule(600_000, handler.spec(1));

            assertThat(queue.nextDeadline()).isEqualTo(600_000);
        }
    }
}
