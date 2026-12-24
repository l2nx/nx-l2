/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** His siege is played on the booted server. */
class FortressOfResistanceTest {
    @ParameterizedTest(name = "a roll of {0}")
    @CsvSource({"0, 45109", "29, 45109", "30, 47653", "69, 47653", "70, 47247", "99, 47247"})
    void nurka_shouldComeToOneOfHisThreePlaces(int roll, int x) {
        assertThat(FortressOfResistance.placeOfNurka(roll).getX()).isEqualTo(x);
    }
}
