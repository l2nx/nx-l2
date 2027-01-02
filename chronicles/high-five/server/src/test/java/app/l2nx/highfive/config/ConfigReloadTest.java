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
import app.l2nx.highfive.config.ConfigLoader.Settings;
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/** Alone: it assigns every setting of the server, though it puts them all back. */
@Isolated
@ResourceLock("ServerConfig")
class ConfigReloadTest {
    private final ConfigReload reload = (ConfigReload) ConfigLoader.reload();
    private final Map<Field, Object> before = reload.fields();
    private MockedStatic<ItemData> items;

    @BeforeEach
    void start() {
        ServerConfig.DATAPACK_ROOT = new File(".");
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));
        items = mockStatic(ItemData.class);
        items.when(ItemData::getInstance).thenReturn(data);
    }

    @AfterEach
    void restore() {
        items.close();
        ConfigReload.restore(before);
    }

    @Test
    void swap_shouldTakeTheFilesOfTheDatapack_andTheNewValue() throws Exception {
        final ConfigFiles files = reload.read();
        file(files, "Custom/Rebirth.ini").setProperty("RebirthItemAmount", "750");

        reload.swap(files);

        assertThat(RebirthConfig.REBIRTH_ITEM_AMOUNT).isEqualTo(750);
    }

    @Test
    void swap_shouldLeaveWhatOnlyARestartChanges() throws Exception {
        ServerConfig.HEX_ID = new byte[] {1, 2};
        final ConfigFiles files = reload.read();

        reload.swap(files);

        assertThat(ServerConfig.HEX_ID).containsExactly(1, 2);
        assertThat(ServerConfig.GAME_SERVER_HOSTS).isSameAs(hosts());
    }

    /** The class of Rebirth.ini is read when that of MerchantZeroSellPrice.ini has been assigned. */
    @ParameterizedTest(name = "{1} = {2} in {0}")
    @CsvSource({
        "Custom/Rebirth.ini, RebirthMin, fast",
        "Custom/Rebirth.ini, RebirthSkillDeleteWhitelist, '7816,none'",
        "Custom/MerchantZeroSellPrice.ini, MerchantZeroSellPrice, maybe"
    })
    void swap_shouldNameTheSettingAndPutEverythingBack_whenAValueIsBad(String name, String key, String value)
            throws Exception {
        reload.swap(reload.read());
        final Map<String, String> expected = contents();
        final ConfigFiles files = reload.read();
        file(files, "Custom/MerchantZeroSellPrice.ini").setProperty("MerchantZeroSellPrice", "True");
        file(files, "Custom/Rebirth.ini").setProperty("RebirthMaxCount", "76");
        file(files, name).setProperty(key, value);

        assertThatThrownBy(() -> reload.swap(files))
                .hasMessageContaining(key)
                .hasMessageContaining(new File(name).getName());

        assertThat(contents()).isEqualTo(expected);
    }

    @Test
    void swap_shouldNameTheFileAndPutEverythingBack_whenAFileIsGone() throws Exception {
        reload.swap(reload.read());
        final Map<String, String> expected = contents();
        final ConfigFiles files = reload.read();
        file(files, "Custom/MerchantZeroSellPrice.ini").setProperty("MerchantZeroSellPrice", "True");
        files.settings().remove(ConfigReader.key(new File("config/Custom/Rebirth.ini")));

        assertThatThrownBy(() -> reload.swap(files)).hasMessageContaining("Rebirth.ini");

        assertThat(contents()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"l2nx.birthday.gift", "l2nx.fishing.championship.prize-item"})
    void swap_shouldNameTheSettingAndPutEverythingBack_whenItNamesNoItem(String setting) throws Exception {
        reload.swap(reload.read());
        final Map<String, String> expected = contents();
        final ConfigFiles read = reload.read();
        final StandardEnvironment changed = new StandardEnvironment();
        changed.getPropertySources().addFirst(new MapPropertySource("changed", Map.of(setting, 2_000_000_001)));
        final AtomicBoolean inPlace = new AtomicBoolean();
        final ConfigFiles files = new ConfigFiles(
                read.settings(),
                read.chatFilter(),
                new ReloadableSettings.Read(changed, List.of(), () -> inPlace.set(true)));
        when(ItemData.getInstance().getTemplate(2_000_000_001)).thenReturn(null);

        assertThatThrownBy(() -> reload.swap(files))
                .hasMessageContaining(setting)
                .hasMessageContaining("2000000001");

        assertThat(inPlace).isFalse();
        assertThat(contents()).isEqualTo(expected);
    }

    private Object hosts() {
        return before.entrySet().stream()
                .filter(entry -> entry.getKey().getName().equals("GAME_SERVER_HOSTS"))
                .findFirst()
                .orElseThrow()
                .getValue();
    }

    private static Properties file(ConfigFiles files, String name) {
        return files.settings().get(ConfigReader.key(Path.of("config", name).toFile()));
    }

    /** By value and with what is final too: a list emptied in place would look the same by its reference. */
    private static Map<String, String> contents() {
        final Map<String, String> contents = new TreeMap<>();
        Stream.concat(
                        Stream.of(ServerConfig.class),
                        ConfigLoader.SETTINGS.stream().map(Settings::type))
                .flatMap(type -> Stream.of(type.getDeclaredFields()))
                .filter(field -> Modifier.isStatic(field.getModifiers()) && !field.isSynthetic())
                .forEach(field -> contents.put(
                        field.getDeclaringClass().getSimpleName() + "." + field.getName(),
                        org.assertj.core.presentation.StandardRepresentation.STANDARD_REPRESENTATION.toStringOf(
                                ConfigReload.get(field))));
        return contents;
    }
}
