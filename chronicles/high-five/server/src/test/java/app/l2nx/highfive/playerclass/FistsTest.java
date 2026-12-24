/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FistsTest {
    @ParameterizedTest(name = "class {0}: {1}")
    @CsvSource({
        "0, 246", "9, 246", "10, 251", "17, 251", "18, 244", "24, 244", "25, 249", "30, 249", "31, 245", "37, 245",
        "38, 250", "43, 250", "44, 248", "48, 248", "49, 252", "52, 252", "53, 247", "57, 247", "88, 246", "115, 246",
        "123, 246"
    })
    void itemOf_shouldFollowTheRace_upToTheSecondClass(int classId, int item) {
        assertThat(Fists.itemOf(classId)).isEqualTo(item);
    }
}
