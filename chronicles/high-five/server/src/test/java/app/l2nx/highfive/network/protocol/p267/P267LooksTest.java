/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class P267LooksTest {
    @ParameterizedTest(name = "face {0} -> {1}")
    @CsvSource({"0, 0", "2, 2", "4, 2"})
    void face_shouldStayWithinTheHighFiveFaces(int face, int expected) {
        assertThat(P267Looks.face(face)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "hair {0}, female {1} -> {2}")
    @CsvSource({"4, false, 4", "8, false, 4", "6, true, 6", "11, true, 6"})
    void hairStyle_shouldStayWithinTheHighFiveStylesOfTheSex(int style, boolean female, int expected) {
        assertThat(P267Looks.hairStyle(style, female)).isEqualTo(expected);
    }
}
