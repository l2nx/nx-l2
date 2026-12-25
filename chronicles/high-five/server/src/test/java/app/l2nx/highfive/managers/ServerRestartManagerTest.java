/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServerRestartManagerTest {
    private static final List<LocalTime> TWICE_A_DAY = List.of(LocalTime.of(12, 0), LocalTime.of(20, 0));

    /** 25 December 2026 is a Friday. */
    @ParameterizedTest
    @CsvSource({
        "2026-12-25T09:00Z, 2026-12-25T12:00Z",
        "2026-12-25T13:00Z, 2026-12-25T20:00Z",
        "2026-12-25T21:00Z, 2026-12-26T12:00Z"
    })
    void next_shouldBeTheFirstOfTheTimesStillToCome(ZonedDateTime now, ZonedDateTime expected) {
        assertThat(ServerRestartManager.next(now, TWICE_A_DAY, Set.of())).isEqualTo(expected);
    }

    @Test
    void next_shouldWaitForOneOfTheDays() {
        final ZonedDateTime now = ZonedDateTime.parse("2026-12-25T13:00Z");

        final ZonedDateTime actual =
                ServerRestartManager.next(now, TWICE_A_DAY, Set.of(DayOfWeek.FRIDAY, DayOfWeek.WEDNESDAY));

        assertThat(actual).isEqualTo(ZonedDateTime.parse("2026-12-25T20:00Z"));
        assertThat(ServerRestartManager.next(now, TWICE_A_DAY, Set.of(DayOfWeek.WEDNESDAY)))
                .isEqualTo(ZonedDateTime.parse("2026-12-30T12:00Z"));
    }
}
