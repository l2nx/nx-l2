/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances.RimKamaloka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RimGradeTest {
    @ParameterizedTest(name = "{0} Kanabions, {1} Dopplers, {2} Voiders: grade {3}")
    @CsvSource({
        "0, 0, 0, 0",
        "9, 90, 90, 0",
        "10, 0, 0, 1",
        "10, 9, 0, 1",
        "10, 10, 0, 2",
        "10, 0, 5, 2",
        "10, 17, 1, 2",
        "10, 18, 1, 3",
        "10, 9, 10, 3",
        "10, 10, 10, 4",
        "10, 39, 0, 4",
        "10, 40, 0, 5",
        "10, 0, 25, 5",
        "10, 1000, 1000, 5",
        "40, 39, 0, 1",
        "40, 40, 0, 2"
    })
    void of_shouldCompareTheCalledWithTheKanabions(int kanabions, int dopplers, int voiders, int expected) {
        assertThat(RimGrade.of(kanabions, dopplers, voiders)).isEqualTo(expected);
    }
}
