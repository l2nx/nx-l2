/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GameTimeTaskManagerTest {
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");

    // 00:59:59 CET, the last second of a night, on the day the clocks jump from 02:00 to 03:00.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest(Instant.parse("2026-03-28T23:59:59Z"), WARSAW);

    @Nested
    class IsNightAt {
        @ParameterizedTest(name = "{0} -> night {1}")
        @CsvSource({
            "00:00, true",
            "00:59:59.999, true",
            "01:00, false",
            "03:59:59, false",
            "04:00, true",
            "05:00, false",
            "20:30, true",
            "23:59:59, false"
        })
        void isNightAt_shouldBeTheFirstRealHourOfEveryFour(LocalTime localTime, boolean expected) {
            assertThat(GameTimeTaskManager.isNightAt(localTime)).isEqualTo(expected);
        }
    }

    @Nested
    class NextChangeAt {
        @ParameterizedTest(name = "{0} in {1} -> {2}")
        @CsvSource({
            "2026-01-05T00:30:00Z, UTC, 2026-01-05T01:00:00Z",
            "2026-01-05T01:00:00Z, UTC, 2026-01-05T04:00:00Z",
            "2026-01-05T22:00:00Z, UTC, 2026-01-06T00:00:00Z",
            "2026-03-29T00:30:00Z, Europe/Warsaw, 2026-03-29T02:00:00Z",
            "2026-10-24T23:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z",
            "2026-10-25T00:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z",
            "2026-10-25T01:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z"
        })
        void nextChangeAt_shouldFollowTheLocalTimeOfDay(Instant now, ZoneId zone, Instant expected) {
            final Instant actual = GameTimeTaskManager.nextChangeAt(now.atZone(zone));

            assertThat(actual).isEqualTo(expected);
            assertThat(GameTimeTaskManager.isNightAt(
                            actual.minusMillis(1).atZone(zone).toLocalTime()))
                    .as("night or day flips at the change")
                    .isNotEqualTo(
                            GameTimeTaskManager.isNightAt(actual.atZone(zone).toLocalTime()));
        }
    }

    @Nested
    class Start {
        @Test
        void start_shouldTakeTheNightOfTheLocalTime_andFlipToDayOnce_whenDawnComes() {
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(WorldLoopExtension.callInPass(manager::isNight)).isFalse();
            assertThat(manager.changes()).containsExactly(true, false);
        }

        @Test
        void start_shouldFlipToNight_atLocalFourInTheMorning_onDaylightSavingDay() {
            // Dawn at 01:00 CET; the clocks jump from 02:00 to 03:00, so 04:00 CEST is two hours later.
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofHours(2).minusSeconds(1));
            final List<Boolean> beforeChange = List.copyOf(manager.changes());
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(beforeChange).containsExactly(true, false);
            assertThat(manager.changes()).containsExactly(true, false, true);
        }

        @Test
        void start_shouldStillFlipAtTheNextChange_whenAListenerThrows() {
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            manager.failNextChange();
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofHours(2));

            assertThat(manager.changes()).containsExactly(true, false, true);
            assertThat(WorldLoopExtension.callInPass(manager::isNight)).isTrue();
        }
    }

    private static final class RecordingManager extends GameTimeTaskManager {
        private final List<Boolean> changes = new ArrayList<>();
        private boolean failNext;

        @Override
        void onChange(boolean night) {
            changes.add(night);
            if (failNext) {
                failNext = false;
                throw new IllegalStateException("listener failed");
            }
        }

        void failNextChange() {
            failNext = true;
        }

        List<Boolean> changes() {
            return changes;
        }
    }
}
