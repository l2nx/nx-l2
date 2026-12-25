// SPDX-FileCopyrightText: 2026 L2NX contributors
// SPDX-License-Identifier: Apache-2.0
package app.l2nx.highfive.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ResourceLock("GameSettings.COMMUNITY_BOARD")
class CommunityBoardSettingsTest {
    @Test
    void placeOf_shouldKnowThePlacesOfTheSettingAndNoOthers() {
        try (ChangedSetting<CommunityBoardSettings> _ = ChangedSetting.of(
                GameSettings.COMMUNITY_BOARD,
                "custom.teleports.places=Giran 82698 148638 -3473, Orc -44211 -113521 -241")) {
            final CommunityBoardSettings.Teleports teleports =
                    GameSettings.COMMUNITY_BOARD.get().custom().teleports();

            assertThat(teleports.placeOf("Orc")).isEqualTo(new Location(-44211, -113521, -241));
            assertThat(teleports.placeOf("Aden")).isNull();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Giran", "Giran 1 2", "Giran 1 2 z", "Giran,1,2,3"})
    void teleport_shouldBeRefused_whenItIsNoPlace(String written) {
        assertThatThrownBy(() -> BoardTeleport.of(written))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(written);
    }
}
