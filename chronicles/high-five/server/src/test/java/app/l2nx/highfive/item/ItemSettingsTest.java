/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.ITEM")
class ItemSettingsTest {
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"-1, 9223372036854775807", "0, 0", "500, 500"})
    void maxAdena_shouldBeWithoutALimit_atMinusOne(String written, long expected) {
        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.ITEM, "max-adena=" + written)) {
            assertThat(GameSettings.ITEM.get().maxAdena()).isEqualTo(expected);
        }
    }
}
