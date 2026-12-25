/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.Setting;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RaidBossSettingsTest {
    @ParameterizedTest(name = "place {0}: {1}")
    @CsvSource({"1, 1250", "2, 900", "10, 100", "11, 25", "50, 25", "51, 12", "100, 12"})
    void reputationFor_shouldDependOnThePlace(int place, int reputation) {
        final RaidBossSettings.Ranking ranking =
                Setting.of(RaidBossSettings.class).get().ranking();

        assertThat(ranking.reputationFor(place)).isEqualTo(reputation);
    }
}
