/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.Setting;
import java.util.Set;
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

    @ParameterizedTest(name = "grand {0}, in an instance {1}, id {2}: spawn {3}, death {4}")
    @CsvSource({
        "false, false, 1, true, false",
        "false, true, 1, false, false",
        "false, false, 2, false, false",
        "true, false, 1, false, true",
        "true, true, 1, false, true",
        "true, false, 3, false, false"
    })
    void announcements_shouldAskTheKindTheInstanceAndTheSilentOnes(
            boolean grand, boolean inInstance, int id, boolean spawn, boolean death) {
        final RaidBossSettings.Announcements announcements = new RaidBossSettings.Announcements(
                new RaidBossSettings.Announced(true, false, false),
                new RaidBossSettings.Announced(false, true, true),
                Set.of(2),
                Set.of(3));

        assertThat(announcements.tellOfSpawn(id, grand, inInstance)).isEqualTo(spawn);
        assertThat(announcements.tellOfDeath(id, grand, inInstance)).isEqualTo(death);
    }
}
