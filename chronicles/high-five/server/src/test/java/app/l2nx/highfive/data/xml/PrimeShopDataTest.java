/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.shop.ShopSettings;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.SHOP")
class PrimeShopDataTest {
    @Nested
    class Load {
        // The mall is off out of the box, so no start with the default settings reads its file.
        @Test
        void load_shouldTakeTheProductsOfTheDatapack_whenTheMallIsOn() {
            try (MockedStatic<ItemData> items = mockStatic(ItemData.class);
                    ChangedSetting<ShopSettings> _ = ChangedSetting.of(GameSettings.SHOP, "mall.enabled=true")) {
                items.when(ItemData::getInstance).thenReturn(mock(ItemData.class));

                assertThat(new PrimeShopData().getAllItems()).isNotEmpty();
            }
        }
    }
}
