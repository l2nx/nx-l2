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

import app.l2nx.highfive.data.xml.ItemData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
class ConfigLoaderTest {
    private static final int UNKNOWN_GIFT = 2_000_000_001;

    private int previousGift;

    @BeforeEach
    void setGift() {
        previousGift = GeneralConfig.ALT_BIRTHDAY_GIFT;
    }

    @AfterEach
    void restoreGift() {
        GeneralConfig.ALT_BIRTHDAY_GIFT = previousGift;
    }

    @Nested
    class Reload {
        @Test
        void reload_shouldFailNamingTheGift_whenTheReloadedBirthdayGiftIsNoItemTemplate() {
            final ItemData itemData = mock(ItemData.class);
            when(itemData.getTemplate(anyInt())).thenReturn(null);
            try (MockedStatic<ItemData> items = mockStatic(ItemData.class);
                    MockedStatic<ConfigLoader> loader = mockStatic(ConfigLoader.class)) {
                items.when(ItemData::getInstance).thenReturn(itemData);
                // Stands for reading the files, which a stub must never do: they reset settings other tests run on.
                loader.when(ConfigLoader::init).thenAnswer(call -> {
                    GeneralConfig.ALT_BIRTHDAY_GIFT = UNKNOWN_GIFT;
                    return null;
                });
                loader.when(ConfigLoader::reload).thenCallRealMethod();
                loader.when(ConfigLoader::checkItemTemplates).thenCallRealMethod();

                assertThatThrownBy(ConfigLoader::reload)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("AltBirthdayGift")
                        .hasMessageContaining(Integer.toString(UNKNOWN_GIFT));
            }
        }
    }
}
