/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import java.time.DayOfWeek;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class InstanceScriptTest {
    @Nested
    class NextReset {
        // The clock of the extension stands at noon of Monday, 5 January 2026, UTC.
        @ParameterizedTest(name = "{0} {1}:{2}")
        @CsvSource(
                nullValues = "daily",
                value = {
                    "MONDAY,     6, 30, 2026-01-12T06:30:00Z",
                    "MONDAY,    12,  0, 2026-01-12T12:00:00Z",
                    "MONDAY,    18,  0, 2026-01-05T18:00:00Z",
                    "TUESDAY,    6, 30, 2026-01-06T06:30:00Z",
                    "WEDNESDAY,  6, 30, 2026-01-07T06:30:00Z",
                    "THURSDAY,   6, 30, 2026-01-08T06:30:00Z",
                    "FRIDAY,     6, 30, 2026-01-09T06:30:00Z",
                    "SATURDAY,   6, 30, 2026-01-10T06:30:00Z",
                    "SUNDAY,     6, 30, 2026-01-11T06:30:00Z",
                    "SUNDAY,    18,  0, 2026-01-11T18:00:00Z",
                    "daily,      6, 30, 2026-01-06T06:30:00Z",
                    "daily,     18,  0, 2026-01-05T18:00:00Z"
                })
        void nextReset_shouldBeTheFirstOneAhead(DayOfWeek day, int hour, int minute, Instant expected) {
            final long actual = InstanceScript.nextReset(new InstanceReenterTimeHolder(day, hour, minute));

            assertThat(Instant.ofEpochMilli(actual)).isEqualTo(expected);
        }
    }
}
