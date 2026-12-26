/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.fishing.FishingSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.FISHING")
class ConfigLoaderTest {
    @Test
    void checkItemTemplates_shouldNameThePrizeOfTheFishingChampionship_whenItIsNoItem() {
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));
        when(data.getTemplate(2_000_000_001)).thenReturn(null);

        try (MockedStatic<ItemData> items = mockStatic(ItemData.class);
                ChangedSetting<FishingSettings> _ =
                        ChangedSetting.of(GameSettings.FISHING, "championship.prize-item=2000000001")) {
            items.when(ItemData::getInstance).thenReturn(data);

            assertThatThrownBy(ConfigLoader::checkItemTemplates)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("l2nx.fishing.championship.prize-item")
                    .hasMessageContaining("2000000001");
        }
    }
}
