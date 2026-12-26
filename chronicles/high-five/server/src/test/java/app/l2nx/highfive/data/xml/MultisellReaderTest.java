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
import java.io.File;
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
@ResourceLock("GameSettings.SHOP")
class MultisellReaderTest {
    private static final int RING = 1;
    private static final int NECKLACE = 2;
    private static final int SWORD = 3;
    private static final int CRYSTAL = 1460;

    private final ChangedSetting<?> shop = ChangedSetting.of(GameSettings.SHOP);

    /** Fame for fame: no item has to be known. */
    private static final String ENTRY =
            "<item><ingredient id=\"-300\" count=\"1\" /><production id=\"-300\" count=\"1\" /></item></list>";

    @TempDir
    private Path folder;

    @BeforeEach
    void writeGoodList() throws IOException {
        write(1, "useRate=\"2.5\">" + ENTRY);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"><item>", "useRate=\"0\">" + ENTRY, "><npcs><npc>smith</npc></npcs>" + ENTRY})
    void read_shouldNameTheFile_whenItIsBad(String content) throws IOException {
        write(2, content);

        assertThatThrownBy(reader()::read).hasMessageContaining("2.xml");
    }

    @Test
    void read_shouldTakeTheRate() {
        final Map<Integer, ListContainer> lists = reader().read();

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
        write(2, """
            ><item>
                <ingredient id="57" count="%d" />
                <production id="%d" count="1" />
                %s
            </item></list>
            """.formatted(price, first, second == 0 ? "" : "<production id=\"" + second + "\" count=\"1\" />"));

        try (HeldItems items = new HeldItems()) {
            items.template(57);
            items.template(RING, "price", 600);
            items.template(NECKLACE, "price", 800);
            items.template(CRYSTAL, "price", 9_000);
            items.weapon(SWORD, "price", 2_400, "crystal_type", "B", "crystal_count", 1);

            assertThat(reader().read().get(2).getEntries())
                    .singleElement()
                    .extracting(entry -> entry.getIngredients().getFirst().getItemCount())
                    .isEqualTo(expected);
        }
    }

    @Test
    void read_shouldLeaveAPriceThatIsNotAdenaAlone() throws IOException {
        shop.to("prices-raised=true");
        write(2, """
            ><item>
                <ingredient id="57" count="100" />
                <ingredient id="2" count="1" />
                <production id="1" count="1" />
            </item></list>
            """);

        try (HeldItems items = new HeldItems()) {
            items.template(57);
            items.template(RING, "price", 600);
            items.template(NECKLACE, "price", 800);

            assertThat(reader().read().get(2).getEntries().getFirst().getIngredients())
                    .extracting(Ingredient::getItemCount)
                    .containsExactly(100L, 1L);
        }
    }

    @Test
    void read_shouldTakeTheListOfTheOperator_insteadOfTheOneOfTheServer() throws IOException {
        Files.createDirectory(folder.resolve("custom"));
        Files.move(folder.resolve("1.xml"), folder.resolve("custom/1.xml"));
        write(1, "useRate=\"4\">" + ENTRY);

        assertThat(reader().read().get(1).getUseRate()).isEqualTo(2.5);
    }

    /** @param rest of the list, from its attributes on */
    private void write(int id, String rest) throws IOException {
        Files.writeString(folder.resolve(id + ".xml"), """
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s" %s
            """.formatted(new File("data/xsd/multisell.xsd").toURI(), rest));
    }

    private MultisellReader reader() {
        return new MultisellReader() {
            @Override
            public void parseDatapackDirectory(String path, boolean recursive) {
                final File read =
                        path.endsWith("custom") ? folder.resolve("custom").toFile() : folder.toFile();
                if (read.isDirectory()) {
                    parseDirectory(read, recursive, 1);
                }
            }
        };
    }
}
