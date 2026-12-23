/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.mechanics.multisell.ListContainer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MultisellReaderTest {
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

    private MultisellReader reader(boolean refusesBadFiles) {
        return new MultisellReader(refusesBadFiles) {
            @Override
            public boolean parseDatapackDirectory(String path, boolean recursive) {
                return parseDirectory(folder.toFile(), recursive, 1);
            }
        };
    }
}
