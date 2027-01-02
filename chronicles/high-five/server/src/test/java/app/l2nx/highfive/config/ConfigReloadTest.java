/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ReloadableSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

@ResourceLock("ServerConfig")
class ConfigReloadTest {
    private static final int NO_ITEM = 2_000_000_001;

    private final ConfigReload reload = new ConfigReload();
    private final AtomicBoolean inPlace = new AtomicBoolean();
    private final List<String> before = ServerConfig.FILTER_LIST;
    private MockedStatic<ItemData> items;

    @BeforeEach
    void start() {
        ServerConfig.FILTER_LIST = List.of("old");
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));
        when(data.getTemplate(NO_ITEM)).thenReturn(null);
        items = mockStatic(ItemData.class);
        items.when(ItemData::getInstance).thenReturn(data);
    }

    @AfterEach
    void restore() {
        items.close();
        ServerConfig.FILTER_LIST = before;
    }

    private ConfigFiles files(Map<String, Object> settings) {
        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("changed", settings));
        return new ConfigFiles(
                List.of("new"),
                new ReloadableSettings.Read(environment, List.of("l2nx.game.server-id"), () -> inPlace.set(true)));
    }

    @Test
    void swap_shouldPutTheSettingsAndTheChatFilterInPlace_andNameWhatNeedsAStart() {
        reload.swap(files(Map.of()));

        assertThat(inPlace).isTrue();
        assertThat(ServerConfig.FILTER_LIST).containsExactly("new");
        assertThat(reload.getNeedsAStart()).containsExactly("l2nx.game.server-id");
    }

    @ParameterizedTest
    @ValueSource(strings = {"l2nx.birthday.gift", "l2nx.fishing.championship.prize-item"})
    void swap_shouldNameTheSettingAndChangeNothing_whenItNamesNoItem(String setting) {
        final ConfigFiles files = files(Map.of(setting, NO_ITEM));

        assertThatThrownBy(() -> reload.swap(files))
                .hasMessageContaining(setting)
                .hasMessageContaining("2000000001");

        assertThat(inPlace).isFalse();
        assertThat(ServerConfig.FILTER_LIST).containsExactly("old");
    }
}
