/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DailyTimerTest {
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final LocalTime TIME = LocalTime.of(6, 30);

    private final List<LocalDateTime> actual = new ArrayList<>();

    @Nested
    class InSpring {
        @RegisterExtension
        static final WorldLoopExtension WORLD =
                WorldLoopExtension.perTest(Instant.parse("2026-03-27T12:00:00Z"), WARSAW);

        @Test
        void work_shouldKeepItsHour_whenTheClocksGoForward() {
            runFor(4);

            assertThat(actual)
                    .containsExactly(
                            LocalDateTime.parse("2026-03-28T06:30"),
                            LocalDateTime.parse("2026-03-29T06:30"),
                            LocalDateTime.parse("2026-03-30T06:30"),
                            LocalDateTime.parse("2026-03-31T06:30"));
        }
    }

    @Nested
    class InAutumn {
        @RegisterExtension
        static final WorldLoopExtension WORLD =
                WorldLoopExtension.perTest(Instant.parse("2026-10-24T01:00:00Z"), WARSAW);

        @Test
        void work_shouldKeepItsHour_whenTheClocksGoBack() {
            runFor(3);

            assertThat(actual)
                    .containsExactly(
                            LocalDateTime.parse("2026-10-24T06:30"),
                            LocalDateTime.parse("2026-10-25T06:30"),
                            LocalDateTime.parse("2026-10-26T06:30"));
        }
    }

    @Nested
    @ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
    class OnACorrectedClock {
        @Test
        void work_shouldWaitForItsHour_whenTheWallClockIsPutBackMeanwhile(ManualGameClock clock) {
            WorldLoopExtension.runInPass(() -> DailyTimer.start(
                    TIME,
                    () -> actual.add(LocalDateTime.now(ClockBridge.wallClock()).truncatedTo(ChronoUnit.MINUTES))));

            clock.advanceWall(Duration.ofMinutes(-2));
            WorldLoopExtension.passAfter(Duration.ofMinutes(18 * 60 + 30));
            assertThat(actual).isEmpty();

            WorldLoopExtension.passAfter(Duration.ofMinutes(2));
            assertThat(actual).containsExactly(LocalDateTime.parse("2026-01-06T06:30"));
        }
    }

    private void runFor(int days) {
        WorldLoopExtension.runInPass(
                () -> DailyTimer.start(TIME, () -> actual.add(LocalDateTime.now(ClockBridge.wallClock()))));
        for (int i = 0; i < days * 48; i++) {
            WorldLoopExtension.passAfter(Duration.ofMinutes(30));
        }
    }
}
