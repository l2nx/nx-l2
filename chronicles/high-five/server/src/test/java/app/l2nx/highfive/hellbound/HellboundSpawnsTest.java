/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.data.xml.NpcData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class HellboundSpawnsTest {
    private static final Path SCHEMA = Path.of("../datapack/data/xsd/hellboundSpawns.xsd");

    @TempDir
    Path folder;

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<npc id=\"22320\"><location x=\"here\" y=\"1\" z=\"1\"/><respawn delay=\"60\"/></npc>",
                "<npc id=\"22320\"><respawn delay=\"60\"/></npc>",
                "<npc id=\"22320\">"
            })
    void mistake_shouldStopTheStart_withTheFileAndTheLine(String npc) throws IOException {
        final Path file = write(npc);

        assertThatThrownBy(() -> new HellboundSpawns().parseFile(file.toFile()))
                .hasMessageContaining("HellboundSpawns.xml")
                .hasMessageContaining("line ");
    }

    @Test
    void unknownNpc_shouldStopTheStart_withTheFileAndItsId() throws IOException {
        final Path file = write("<npc id=\"99999\"><location x=\"1\" y=\"1\" z=\"1\"/><respawn delay=\"60\"/></npc>");

        try (MockedStatic<NpcData> npcs = mockStatic(NpcData.class)) {
            npcs.when(NpcData::getInstance).thenReturn(mock(NpcData.class));
            assertThatThrownBy(() -> new HellboundSpawns().parseFile(file.toFile()))
                    .hasMessageContaining("HellboundSpawns.xml")
                    .hasMessageContaining("99999");
        }
    }

    private Path write(String npc) throws IOException {
        final Path file = folder.resolve("HellboundSpawns.xml");
        Files.writeString(file, """
                <?xml version="1.0" encoding="UTF-8"?>
                <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                %s
                </list>
                """.formatted(SCHEMA.toUri(), npc));
        return file;
    }
}
