/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.spawns;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class SpawnHeightsTest {
    private static final int BLOODY_KARIK = 22854;
    private static final int BLOODY_KARINNESS = 22856;

    private static final List<Height> HEIGHTS = read();

    @Test
    void z_shouldLieWithinTheWorld_forEverySpawnOfTheDatapack() {
        assertThat(HEIGHTS)
                .isNotEmpty()
                .allSatisfy(spawn -> assertThat(spawn.z()).isBetween(-16_384, 16_383));
    }

    @Test
    void z_shouldBeInTheCaves_forTheBloodyOnesOfTheLairOfAntharas() {
        final List<Height> bloodyOnes = HEIGHTS.stream()
                .filter(spawn -> spawn.file().equals("24_21.xml"))
                .filter(spawn -> Set.of(BLOODY_KARIK, BLOODY_KARINNESS).contains(spawn.npcId()))
                .toList();

        assertThat(bloodyOnes)
                .isNotEmpty()
                .allSatisfy(spawn -> assertThat(spawn.z()).isLessThan(-3_000));
    }

    private static List<Height> read() {
        final List<Height> heights = new ArrayList<>();
        new IXmlReader() {
            @Override
            public void load() {
                parseDatapackDirectory("data/spawns", true);
            }

            @Override
            public void parseDocument(Document document, File file) {
                final NodeList npcs = document.getElementsByTagName("npc");
                for (int i = 0; i < npcs.getLength(); i++) {
                    final Element npc = (Element) npcs.item(i);
                    if (npc.hasAttribute("z")) {
                        heights.add(new Height(
                                file.getName(),
                                Integer.parseInt(npc.getAttribute("id")),
                                Integer.parseInt(npc.getAttribute("z"))));
                    }
                }
            }
        }.load();
        return heights;
    }

    private record Height(String file, int npcId, int z) {}
}
