/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.boot.settings.Setting;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock("GameSettings.CLAN")
@ResourceLock("GameSettings.CLAN_HALL_SIEGE")
@ResourceLock("GameSettings.FORT_SIEGE")
@ResourceLock("GameSettings.GRACIA")
@ResourceLock("GameSettings.OLYMPIAD")
@ResourceLock("GameSettings.PVP")
@ResourceLock("GameSettings.RAID_BOSS")
@ResourceLock("GameSettings.UNDERGROUND_COLISEUM")
class SettingsOnPagesTest {
    static Stream<String> names() {
        return SettingsOnPages.names().stream().sorted();
    }

    @ParameterizedTest
    @MethodSource("names")
    void fill_shouldShowTheSettingOfThatName(String name) {
        final Setting<?> group = Stream.concat(GameSettings.RELOADABLE.stream(), GameSettings.OF_THE_START.stream())
                .filter(setting -> name.startsWith(setting.prefix() + "."))
                .findFirst()
                .orElseThrow();
        final String inTheGroup = name.substring(group.prefix().length() + 1);

        final String unit = name.endsWith("-after") ? group == GameSettings.CLAN ? "d" : "m" : "";

        try (ChangedSetting<?> _ = ChangedSetting.of(group, inTheGroup + "=4321" + unit)) {
            assertThat(SettingsOnPages.fill("at least %" + name + "%, %objectId%"))
                    .isEqualTo("at least 4321, %objectId%");
        }
    }

    @ParameterizedTest
    @CsvSource({"0s, 0", "12h, 1", "24h, 1", "36h, 2"})
    void fill_shouldTellNoShorterTimeThanThereIs(String configured, String shown) {
        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.CLAN, "create-after=" + configured)) {
            assertThat(SettingsOnPages.fill("%l2nx.clan.create-after%")).isEqualTo(shown);
        }
    }

    @Test
    void areNamedIn_shouldRefuseANameThatIsNotOnTheList() {
        assertThatThrownBy(() -> SettingsOnPages.areNamedIn("<html>%l2nx.olympiad.match.buff%</html>"))
                .hasMessageContaining("l2nx.olympiad.match.buff");
    }

    @Test
    void areNamedIn_shouldLeaveOtherPlacesOfAPageAlone() {
        assertThat(SettingsOnPages.areNamedIn("%objectId% has 5% of %name%")).isFalse();
    }
}
