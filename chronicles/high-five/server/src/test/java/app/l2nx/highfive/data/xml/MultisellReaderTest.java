/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.mechanics.multisell.ListContainer;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MultisellReaderTest {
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
