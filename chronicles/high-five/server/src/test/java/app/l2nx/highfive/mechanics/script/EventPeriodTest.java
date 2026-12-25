/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EventPeriodTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 7, 1);

    @ParameterizedTest(name = "{0} on {1}: {2} to {3}")
    @CsvSource({
        "27 02 2008-28 02 2008, 2026-07-01, 2008-02-27, 2008-02-28",
        "15 07-20 07, 2026-07-01, 2026-07-15, 2026-07-20",
        "15 06-20 06, 2026-07-01, 2026-06-15, 2026-06-20",
        "15 12-10 01, 2026-07-01, 2026-12-15, 2027-01-10",
        "15 12-10 01, 2026-12-20, 2026-12-15, 2027-01-10",
        "15 12-10 01, 2027-01-10, 2026-12-15, 2027-01-10",
        "15 12-10 01, 2027-01-11, 2027-12-15, 2028-01-10",
        "20 02-29 02, 2027-01-01, 2027-02-20, 2027-02-28",
        "20 02-29 02, 2028-01-01, 2028-02-20, 2028-02-29"
    })
    void of_shouldReadBothForms_overTheTurnOfTheYearToo(String text, LocalDate today, LocalDate first, LocalDate last) {
        assertThat(EventPeriod.of(text, today)).isEqualTo(new EventPeriod(first, last));
    }

    @ParameterizedTest(name = "{0} within {1}: from {2}")
    @CsvSource({
        "20 12-25 12, 15 12-10 01, 2026-12-20",
        "02 01-05 01, 15 12-10 01, 2027-01-02",
        "20 12-05 01, 15 12-10 01, 2026-12-20",
        "15 12-10 01, 15 12-10 01, 2026-12-15",
        "02 08 2026-05 08 2026, 01 08 2026-10 08 2026, 2026-08-02"
    })
    void part_shouldLieWithinTheDaysOfTheEvent(String drop, String event, LocalDate first) {
        assertThat(EventPeriod.of(event, TODAY).part(drop).first()).isEqualTo(first);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"10 12-20 12", "20 12-20 01", "01 08-05 08", "20 12 2025-22 12 2025"})
    void part_shouldRefuse_whatLiesOutside(String drop) {
        final EventPeriod event = EventPeriod.of("15 12-10 01", TODAY);

        assertThatThrownBy(() -> event.part(drop)).hasMessageContaining(drop);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "",
                "15 07",
                "15.07-20.07",
                "15 07-20 07 2026",
                "20 07 2026-15 07 2026",
                "15 07-15 07",
                "15 13-20 13"
            })
    void of_shouldRefuse_whatIsNoPeriod(String text) {
        assertThatThrownBy(() -> EventPeriod.of(text, TODAY)).isInstanceOf(IllegalArgumentException.class);
    }
}
