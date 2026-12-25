/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.SHOP")
class MultisellReaderTest {
    private static final int RING = 1;
    private static final int NECKLACE = 2;
    private static final int SWORD = 3;
    private static final int CRYSTAL = 1460;

    private final ChangedSetting<?> shop = ChangedSetting.of(GameSettings.SHOP);

    @TempDir
    private Path folder;

    @BeforeEach
    void writeGoodList() throws IOException {
        Files.writeString(folder.resolve("1.xml"), "<list useRate=\"2.5\" />");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"<list><item>", "<list useRate=\"0\" />", "<list><npcs><npc>smith</npc></npcs></list>"})
    void read_shouldNameTheFile_whenAReloadMeetsABadOne(String content) throws IOException {
        Files.writeString(folder.resolve("2.xml"), content);

        assertThatThrownBy(reader(true)::read).hasMessageContaining("2.xml");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"<list><item>", "<list><npcs><npc>smith</npc></npcs></list>"})
    void read_shouldSkipABadFile_atTheStart(String content) throws IOException {
        Files.writeString(folder.resolve("2.xml"), content);

        final Map<Integer, ListContainer> lists = reader(false).read();

        assertThat(lists).containsOnlyKeys(1);
        assertThat(lists.get(1).getUseRate()).isEqualTo(2.5);
    }

    @AfterEach
    void restore() {
        shop.close();
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        "true, one thing sold back for more, 100, 1, 0, 300",
        "true, two things sold back for more together, 500, 1, 2, 700",
        "true, a thing whose crystals bring more, 1000, 3, 0, 4500",
        "true, a price that is high enough, 701, 1, 2, 701",
        "false, the setting is off, 100, 1, 0, 100"
    })
    void read_shouldRaiseAPriceInAdena_toWhatAnNpcGivesForAll(
            boolean corrects, String why, long price, int first, int second, long expected) throws IOException {
        shop.to("prices-raised=" + corrects);
        Files.writeString(folder.resolve("2.xml"), """
            <list><item>
                <ingredient id="57" count="%d" />
                <production id="%d" count="1" />
                %s
            </item></list>
            """.formatted(
                        price, first, second == 0 ? "" : "<production id=\"" + second + "\" count=\"1\" />"));

        try (HeldItems items = new HeldItems()) {
            items.template(57);
            items.template(RING, "price", 600);
            items.template(NECKLACE, "price", 800);
            items.template(CRYSTAL, "price", 9_000);
            items.weapon(SWORD, "price", 2_400, "crystal_type", "B", "crystal_count", 1);

            assertThat(reader(true).read().get(2).getEntries())
                    .singleElement()
                    .extracting(entry -> entry.getIngredients().getFirst().getItemCount())
                    .isEqualTo(expected);
        }
    }

    @Test
    void read_shouldLeaveAPriceThatIsNotAdenaAlone() throws IOException {
        shop.to("prices-raised=true");
        Files.writeString(folder.resolve("2.xml"), """
            <list><item>
                <ingredient id="57" count="100" />
                <ingredient id="2" count="1" />
                <production id="1" count="1" />
            </item></list>
            """);

        try (HeldItems items = new HeldItems()) {
            items.template(RING, "price", 600);

            assertThat(reader(true).read().get(2).getEntries().getFirst().getIngredients())
                    .extracting(Ingredient::getItemCount)
                    .containsExactly(100L, 1L);
        }
    }

    private MultisellReader reader(boolean refusesBadFiles) {
        return new MultisellReader(refusesBadFiles) {
            @Override
            public boolean parseDatapackDirectory(String path, boolean recursive) {
                return parseDirectory(folder.toFile(), recursive, 1);
            }
        };
    }
}
