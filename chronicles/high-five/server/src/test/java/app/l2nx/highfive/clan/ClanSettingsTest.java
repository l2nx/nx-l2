/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClanSettingsTest {
    @ParameterizedTest(name = "{0} to {1}, joined at level {2}: {3}")
    @CsvSource({
        "650, 190, 5, 650",
        "650, 190, 16, 650",
        "650, 190, 17, 630",
        "650, 190, 38, 210",
        "650, 190, 39, 190",
        "650, 190, 40, 190",
        "300, 300, 38, 300",
        "1300, 380, 38, 420"
    })
    void forJoiningAt_shouldFallEvenlyFromTheMostToTheLeast(int most, int least, int level, int points) {
        assertThat(new ClanSettings.Academy(most, least).forJoiningAt(level)).isEqualTo(points);
    }
}
