/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.injection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.load.injection.InjectionProfile.InjectionProfileBuilder;
import app.l2nx.load.scenario.model.MeasuredPhase;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class RunTimelineTest {
    private static final long START = -5_000_000_000L;
    private static final InjectionProfile PROFILE = InjectionProfile.builder()
            .bots(4)
            .ramp(Duration.ofSeconds(1))
            .warmUp(Duration.ofSeconds(2))
            .steady(Duration.ofSeconds(10))
            .rampDown(Duration.ofSeconds(4))
            .build();

    private final RunTimeline timeline = new RunTimeline(PROFILE, MeasuredPhase.STEADY, () -> START);

    private static long at(long millis) {
        return START + TimeUnit.MILLISECONDS.toNanos(millis);
    }

    @Nested
    class Offsets {
        @ParameterizedTest(name = "load bot {0} starts at {1} ms")
        @CsvSource({"0, 0", "1, 250", "2, 500", "3, 750"})
        void startAt_shouldSpreadLoadBotsEvenlyOverTheRamp(int index, long expectedMillis) {
            assertThat(timeline.startAt(index)).isEqualTo(at(expectedMillis));
        }

        @ParameterizedTest(name = "load bot {0} enters {1} ms after the ramp")
        @CsvSource({"0, 0", "1, 500", "2, 1000", "3, 1500"})
        void entersAt_shouldSpreadLoadBotsEvenlyAfterTheRamp(int index, long expectedMillis) {
            final long rampOver = timeline.startAt(3) + timeline.startAt(1) - timeline.startAt(0);

            assertThat(timeline.entersAt(index, Duration.ofSeconds(2)))
                    .isEqualTo(rampOver + TimeUnit.MILLISECONDS.toNanos(expectedMillis));
        }

        @ParameterizedTest(name = "load bot {0} leaves at {1} ms")
        @CsvSource({"0, 13000", "1, 14000", "2, 15000", "3, 16000"})
        void leaveAt_shouldSpreadLoadBotsEvenlyOverTheRampDown(int index, long expectedMillis) {
            assertThat(timeline.leaveAt(index)).isEqualTo(at(expectedMillis));
        }
    }

    @Nested
    class Measured {
        @ParameterizedTest(name = "{0} at {1} ms measured: {2}")
        @CsvSource({
            "STEADY, 2999, false",
            "STEADY, 3000, true",
            "STEADY, 12999, true",
            "STEADY, 13000, false",
            "RAMP, -1, false",
            "RAMP, 0, true",
            "RAMP, 999, true",
            "RAMP, 1000, false"
        })
        void inMeasured_shouldIncludeStartAndExcludeEnd(MeasuredPhase phase, long millis, boolean expected) {
            final RunTimeline actual = new RunTimeline(PROFILE, phase, () -> START);

            assertThat(actual.inMeasured(at(millis))).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0} spans [{1}, {2}) ms")
        @CsvSource({"STEADY, 3000, 13000", "RAMP, 0, 1000"})
        void measuredBounds_shouldFollowThePhase(MeasuredPhase phase, long startMillis, long endMillis) {
            final RunTimeline actual = new RunTimeline(PROFILE, phase, () -> START);

            assertThat(actual.measuredStart()).isEqualTo(at(startMillis));
            assertThat(actual.measuredEnd()).isEqualTo(at(endMillis));
        }

        @Test
        void constructor_shouldAcceptAnEmptySteady_whenMeasuringTheRamp() {
            final InjectionProfile profile = PROFILE.toBuilder()
                    .warmUp(Duration.ZERO)
                    .steady(Duration.ZERO)
                    .rampDown(Duration.ZERO)
                    .build();

            final RunTimeline actual = new RunTimeline(profile, MeasuredPhase.RAMP, () -> START);

            assertThat(actual.measuredEnd()).isEqualTo(at(1000));
            assertThat(actual.end()).isEqualTo(at(1000));
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(MeasuredPhase.class)
        void inMeasured_shouldHold_whenClockOverflowsDuringTheRun(MeasuredPhase phase) {
            final RunTimeline overflowing = new RunTimeline(PROFILE, phase, () -> Long.MAX_VALUE - 1_000);

            assertThat(overflowing.inMeasured(overflowing.measuredStart())).isTrue();
            assertThat(overflowing.inMeasured(overflowing.measuredEnd())).isFalse();
        }
    }

    @Nested
    class Counts {
        @ParameterizedTest(name = "{0}: load bot {1} counts its arrival: {2}")
        @CsvSource({"STEADY, 0, false", "STEADY, 3, false", "RAMP, 0, true", "RAMP, 3, true"})
        void countsArrival_shouldTakeTheIntendedStart(MeasuredPhase phase, int index, boolean expected) {
            final RunTimeline actual = new RunTimeline(PROFILE, phase, () -> START);

            assertThat(actual.countsArrival(index)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}: action at {1} ms counts: {2}")
        @CsvSource({
            "STEADY, 2999, false",
            "STEADY, 3000, true",
            "STEADY, 13000, false",
            "RAMP, 0, false",
            "RAMP, 500, false"
        })
        void countsAction_shouldCountOnlyActionsOfTheSteadyWindow(MeasuredPhase phase, long millis, boolean expected) {
            final RunTimeline actual = new RunTimeline(PROFILE, phase, () -> START);

            assertThat(actual.countsAction(at(millis))).isEqualTo(expected);
        }

        @Test
        void countsLag_shouldFollowTheSteadyWindow_whenItIsMeasured() {
            assertThat(timeline.countsLag(at(2999))).isFalse();
            assertThat(timeline.countsLag(at(3000))).isTrue();
            assertThat(timeline.countsLag(at(13000))).isFalse();
        }

        @Test
        void countsLag_shouldHoldInTheRampUntilEveryLoadBotIsDoneArriving() {
            final RunTimeline actual = new RunTimeline(PROFILE, MeasuredPhase.RAMP, () -> START);
            for (int index = 0; index < PROFILE.bots() - 1; index++) {
                actual.arrivalOver();
            }

            assertThat(actual.countsLag(at(5000)))
                    .as("one load bot still arriving")
                    .isTrue();

            actual.arrivalOver();

            assertThat(actual.countsLag(at(500))).isFalse();
        }
    }

    @Nested
    class AwaitMeasuredEnd {
        private final AtomicLong clock = new AtomicLong(START);

        @Test
        void awaitMeasuredEnd_shouldEndTheRampOnceEveryLoadBotIsDoneArriving() throws InterruptedException {
            final RunTimeline actual = new RunTimeline(PROFILE, MeasuredPhase.RAMP, clock::get);
            clock.set(at(5000));
            for (int index = 0; index < PROFILE.bots() - 1; index++) {
                actual.arrivalOver();
            }

            assertThat(actual.awaitMeasuredEnd(at(5000)))
                    .as("past the ramp, one still arriving")
                    .isFalse();

            actual.arrivalOver();

            assertThat(actual.awaitMeasuredEnd(at(5000))).isTrue();
        }

        @ParameterizedTest(name = "now and until {0} ms -> over {1}")
        @CsvSource({"12999, false", "13000, true", "14000, true"})
        void awaitMeasuredEnd_shouldEndTheSteadyWindowAtItsEnd(long millis, boolean expected)
                throws InterruptedException {
            final RunTimeline actual = new RunTimeline(PROFILE, MeasuredPhase.STEADY, clock::get);
            clock.set(at(millis));

            assertThat(actual.awaitMeasuredEnd(at(millis))).isEqualTo(expected);
        }
    }

    @Nested
    class Opening {
        private static final Duration LONGEST_WAIT = Duration.ofSeconds(60);

        private final AtomicLong clock = new AtomicLong(START);
        private final RunTimeline waiting = new RunTimeline(PROFILE, MeasuredPhase.STEADY, LONGEST_WAIT, clock::get);

        @ParameterizedTest(name = "an event at {0} ms -> the window begins at {1} ms")
        @CsvSource({"500, 3000", "3000, 3000", "20000, 20000", "62999, 62999"})
        void open_shouldBeginTheWindowWithTheEvent_onceTheWarmUpIsOver(long eventMillis, long expectedMillis)
                throws InterruptedException {
            clock.set(at(eventMillis));

            assertThat(waiting.open()).as("the window begins with it").isEqualTo(eventMillis >= 3_000);

            assertThat(waiting.waitsForItsEvent()).isFalse();
            assertThat(waiting.awaitOpening()).isTrue();
            assertThat(waiting.inMeasured(at(expectedMillis - 1))).isFalse();
            assertThat(waiting.inMeasured(at(expectedMillis))).isTrue();
            assertThat(waiting.inMeasured(at(expectedMillis + 9_999))).isTrue();
            assertThat(waiting.inMeasured(at(expectedMillis + 10_000))).isFalse();
            assertThat(waiting.measuredStart()).isEqualTo(at(expectedMillis));
            assertThat(waiting.measuredEnd()).isEqualTo(at(expectedMillis + 10_000));
            assertThat(waiting.leaveAt(0)).isEqualTo(at(expectedMillis + 10_000));
            assertThat(waiting.end()).isEqualTo(at(expectedMillis + 14_000));
        }

        @Test
        void open_shouldChangeNothing_whenItIsCalledAgain() {
            clock.set(at(20_000));
            waiting.open();
            clock.set(at(25_000));

            assertThat(waiting.open()).isFalse();

            assertThat(waiting.measuredStart()).isEqualTo(at(20_000));
        }

        @Test
        void open_shouldChangeNothing_whenTheLongestWaitIsOver() throws InterruptedException {
            clock.set(at(63_000));

            waiting.open();

            assertThat(waiting.awaitOpening()).isFalse();
            assertThat(waiting.inMeasured(at(62_999))).isFalse();
            assertThat(waiting.inMeasured(at(63_000))).isTrue();
        }

        @Test
        void constructor_shouldRefuseTheWait_whenTheRampIsMeasured() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new RunTimeline(PROFILE, MeasuredPhase.RAMP, LONGEST_WAIT, () -> START))
                    .withMessageContaining("steady window");
        }
    }

    @Nested
    class Validate {
        static Stream<Arguments> invalidProfiles() {
            return Stream.of(
                    invalid("no load bots", MeasuredPhase.STEADY, builder -> builder.bots(0), "at least one load bot"),
                    invalid(
                            "empty steady",
                            MeasuredPhase.STEADY,
                            builder -> builder.steady(Duration.ZERO),
                            "needs a positive steady"),
                    invalid(
                            "empty ramp",
                            MeasuredPhase.RAMP,
                            builder -> builder.ramp(Duration.ZERO),
                            "needs a positive ramp"),
                    invalid(
                            "negative ramp",
                            MeasuredPhase.STEADY,
                            builder -> builder.ramp(Duration.ofSeconds(-1)),
                            "ramp must be zero or positive"),
                    invalid(
                            "missing warm-up",
                            MeasuredPhase.RAMP,
                            builder -> builder.warmUp(null),
                            "warm-up must be zero or positive"),
                    invalid("no measured phase", null, builder -> builder, "measured phase is required"));
        }

        private static Arguments invalid(
                String name, MeasuredPhase phase, UnaryOperator<InjectionProfileBuilder> change, String message) {
            return Arguments.of(name, phase, change, message);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidProfiles")
        void constructor_shouldReject_whenProfileIsInvalid(
                String name, MeasuredPhase phase, UnaryOperator<InjectionProfileBuilder> change, String message) {
            final InjectionProfile profile = change.apply(PROFILE.toBuilder()).build();

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new RunTimeline(profile, phase, () -> START))
                    .withMessageContaining(message);
        }
    }

    @Nested
    class Levels {
        private static final InjectionProfile LEVELLED = PROFILE.toBuilder()
                .levels(InjectionProfile.Levels.builder()
                        .increment(2)
                        .count(3)
                        .duration(Duration.ofSeconds(5))
                        .ramp(Duration.ofSeconds(1))
                        .build())
                .build();

        private final RunTimeline levelled = new RunTimeline(LEVELLED, MeasuredPhase.STEADY, () -> START);

        @ParameterizedTest(name = "load bot {0} starts at {1} ms")
        @CsvSource({"0, 0", "3, 750", "4, 6000", "5, 6500", "6, 12000", "7, 12500"})
        void startAt_shouldStartEachLevelAfterThePreviousLevelEnds(int index, long expectedMillis) {
            assertThat(levelled.startAt(index)).isEqualTo(at(expectedMillis));
        }

        @ParameterizedTest(name = "{0} ms -> level {1}")
        @CsvSource({
            "2999, -1",
            "3000, 0",
            "5999, 0",
            "6000, -1",
            "8999, -1",
            "9000, 1",
            "11999, 1",
            "15000, 2",
            "17999, 2",
            "18000, -1"
        })
        void levelAt_shouldFindTheMeasuredWindowOfALevel(long millis, int expected) {
            assertThat(levelled.levelAt(at(millis))).isEqualTo(expected);
        }

        @Test
        void levels_shouldDescribeEveryLevel() {
            assertThat(levelled.levels()).isEqualTo(3);
            assertThat(Stream.of(0, 1, 2).map(levelled::levelBots)).containsExactly(4, 6, 8);
            assertThat(levelled.levelMeasuredStart(1)).isEqualTo(at(9_000));
            assertThat(levelled.levelEnd(2)).isEqualTo(at(18_000));
            assertThat(levelled.measuredStart()).isEqualTo(at(3_000));
            assertThat(levelled.measuredEnd()).isEqualTo(at(18_000));
            assertThat(levelled.end()).isEqualTo(at(22_000));
        }

        @ParameterizedTest(name = "{0} ms measured: {1}")
        @CsvSource({"7000, false", "9500, true"})
        void inMeasured_shouldFollowTheLevelWindows(long millis, boolean expected) {
            assertThat(levelled.inMeasured(at(millis))).isEqualTo(expected);
            assertThat(levelled.countsAction(at(millis))).isEqualTo(expected);
        }

        @ParameterizedTest(name = "load bot {0} counts its arrival: false")
        @CsvSource({"0", "4", "7"})
        void countsArrival_shouldCountNoArrival_whenItStartsInTheRampOfItsLevel(int index) {
            assertThat(levelled.countsArrival(index)).isFalse();
        }

        @ParameterizedTest(name = "load bot {0} leaves at {1} ms")
        @CsvSource({"0, 18000", "4, 20000", "7, 21500"})
        void leaveAt_shouldSpreadEveryLoadBotOverTheRampDownAfterTheLastLevel(int index, long expectedMillis) {
            assertThat(levelled.leaveAt(index)).isEqualTo(at(expectedMillis));
        }

        @Test
        void levels_shouldBeNone_whenTheProfileHasNoLevels() {
            assertThat(timeline.levels()).isZero();
            assertThat(timeline.levelAt(at(5_000))).isEqualTo(-1);
        }

        @Test
        void constructor_shouldReject_whenARunWithLevelsMeasuresTheRamp() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new RunTimeline(LEVELLED, MeasuredPhase.RAMP, () -> START))
                    .withMessageContaining("measures each level like a steady window");
        }

        @Test
        void constructor_shouldReject_whenTheWarmUpTakesTheWholeLevel() {
            var profile = LEVELLED.toBuilder()
                    .levels(LEVELLED.levels().toBuilder()
                            .duration(Duration.ofSeconds(2))
                            .build())
                    .build();

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new RunTimeline(profile, MeasuredPhase.STEADY, () -> START))
                    .withMessageContaining("leaves nothing to measure");
        }
    }
}
