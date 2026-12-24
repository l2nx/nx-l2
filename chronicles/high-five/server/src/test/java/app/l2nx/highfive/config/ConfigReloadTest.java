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

import app.l2nx.highfive.config.ConfigLoader.Settings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** Alone: it assigns every setting of the server, though it puts them all back. */
@Isolated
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
        file(files, "Rates.ini").setProperty("RateXp", "7.5");

        reload.swap(files);

        assertThat(RatesConfig.RATE_XP).isEqualTo(7.5f);
    }

    @Test
    void swap_shouldNameTheSettingsOfTheFloodProtectorThatDoNothingAnyMore() throws Exception {
        final ConfigFiles files = reload.read();
        file(files, "FloodProtector.ini").setProperty("FloodProtectorDropItemPunishmentType", "ban");
        file(files, "FloodProtector.ini").setProperty("FloodProtectorDropItemLogFlooding", "True");

        try (RecordedLogs logs = RecordedLogs.of(FloodProtectorConfig.class)) {
            reload.swap(files);

            assertThat(logs.events())
                    .singleElement()
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .asString()
                    .contains("FloodProtectorDropItemLogFlooding, FloodProtectorDropItemPunishmentType");
        }
        assertThat(FloodProtectorConfig.DROP_ITEM).isEqualTo(10);
    }

    @Test
    void swap_shouldLeaveWhatOnlyARestartChanges() throws Exception {
        ServerConfig.HEX_ID = new byte[] {1, 2};
        ServerConfig.PORT_GAME = 40_000;
        final ConfigFiles files = reload.read();

        reload.swap(files);

        assertThat(ServerConfig.HEX_ID).containsExactly(1, 2);
        assertThat(ServerConfig.PORT_GAME).isEqualTo(40_000);
        assertThat(ServerConfig.GAME_SERVER_HOSTS).isSameAs(hosts());
    }

    /** The last class is read after all the others have been assigned. */
    @ParameterizedTest(name = "{1} = {2} in {0}")
    @CsvSource({
        "Rates.ini, RateXp, fast",
        "Rates.ini, DropAmountMultiplierByItemId, '57,2;58'",
        "Player.ini, AutoLootItemIds, '57,adena'",
        "Player.ini, EnchantBlackList, '7816,none'",
        "Olympiad.ini, OlympiadClassedReward, 13722",
        "Server.ini, CnameTemplate, '['",
        "Custom/Wedding.ini, AllowWedding, maybe"
    })
    void swap_shouldNameTheSettingAndPutEverythingBack_whenAValueIsBad(String name, String key, String value)
            throws Exception {
        reload.swap(reload.read());
        final Map<String, String> expected = contents();
        final ConfigFiles files = reload.read();
        file(files, "Rates.ini").setProperty("RateSp", "77");
        file(files, "Custom/AutoPotions.ini").setProperty("AutoCpItemIds", "1");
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
        file(files, "Rates.ini").setProperty("RateXp", "77");
        files.settings().remove(ConfigReader.key(new File("config/Custom/Wedding.ini")));

        assertThatThrownBy(() -> reload.swap(files)).hasMessageContaining("Wedding.ini");

        assertThat(contents()).isEqualTo(expected);
    }

    @Test
    void swap_shouldNameTheGiftAndPutEverythingBack_whenItIsNoItem() throws Exception {
        reload.swap(reload.read());
        final Map<String, String> expected = contents();
        final ConfigFiles files = reload.read();
        file(files, "General.ini").setProperty("AltBirthdayGift", "2000000001");
        when(ItemData.getInstance().getTemplate(2_000_000_001)).thenReturn(null);

        assertThatThrownBy(() -> reload.swap(files))
                .hasMessageContaining("AltBirthdayGift")
                .hasMessageContaining("2000000001");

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
