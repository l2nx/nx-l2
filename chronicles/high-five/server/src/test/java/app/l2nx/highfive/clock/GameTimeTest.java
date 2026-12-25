/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clock;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.clock.ManualGameClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
class GameTimeTest {
    private static final Instant MIDNIGHT = Instant.parse("2026-01-05T00:00:00Z");
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");

    @Nested
    class TicksAt {
        @Test
        void ticksAt_shouldCountTenthsOfGameSeconds() {
            assertThat(GameTime.ticksAt(1_250)).isEqualTo(12);
            assertThat(GameTime.ticksAt(GameClock.ORIGIN_MILLIS)).isEqualTo((int) (GameClock.ORIGIN_MILLIS / 100));
        }
    }

    @Nested
    class Ticks {
        @Test
        void ticks_shouldFollowTheClock(ManualGameClock clock) {
            final int before = GameTime.ticks();

            clock.advance(Duration.ofMillis(1_200));

            assertThat(GameTime.ticks()).isEqualTo(before + 12);
        }
    }

    @Nested
    class MinutesOfDayAt {
        @Test
        void minutesOfDayAt_shouldBeMidnight_atRealMidnight() {
            assertThat(GameTime.minutesOfDayAt(utc(MIDNIGHT))).isZero();
        }

        @Test
        void minutesOfDayAt_shouldAdvanceSixTimesFaster() {
            assertThat(GameTime.minutesOfDayAt(utc(MIDNIGHT.plusSeconds(10 * 60))))
                    .isEqualTo(60);
            assertThat(GameTime.minutesOfDayAt(utc(MIDNIGHT.plusSeconds(4 * 3_600))))
                    .isZero();
        }

        @Test
        void minutesOfDayAt_shouldStayAnchoredToRealMidnight_afterDaylightSavingShift() {
            final Clock midnightAfterShift = Clock.fixed(Instant.parse("2026-03-29T22:00:00Z"), WARSAW);

            assertThat(GameTime.minutesOfDayAt(midnightAfterShift)).isZero();
        }

        @Test
        void minutesOfDayAt_shouldFollowTheLocalTimeOfDay_onDaylightSavingDay() {
            final Clock threeAmSummerTime = Clock.fixed(Instant.parse("2026-03-29T01:00:00Z"), WARSAW);

            assertThat(GameTime.minutesOfDayAt(threeAmSummerTime)).isEqualTo(18 * 60);
        }
    }

    @Nested
    class UntilAt {
        @ParameterizedTest(name = "{0} min after midnight the show of 20:30 is {1} s away")
        // 0:00, 19:09 and 20:30 of the game, and a minute later.
        @CsvSource({"0, 12300", "191.5, 810", "205, 0", "205.17, 14390"})
        void untilAt_shouldBeRealTime_untilTheNextSuchMomentOfTheGame(double minutes, long seconds) {
            final Clock now = utc(MIDNIGHT.plusMillis(Math.round(minutes * 60_000)));

            assertThat(GameTime.untilAt(now, 20, 30)).isEqualTo(Duration.ofSeconds(seconds));
        }
    }

    private static Clock utc(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }
}
