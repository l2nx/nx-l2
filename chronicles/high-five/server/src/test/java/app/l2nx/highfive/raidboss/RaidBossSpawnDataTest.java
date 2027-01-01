/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class RaidBossSpawnDataTest {

    private static final RaidBossSpawnData DATA = RaidBossSpawnData.getInstance();

    @Nested
    class Load {

        @Test
        void load_shouldReadEveryImportedRow() {
            assertThat(DATA.getSpawns()).hasSize(192);
        }

        @Test
        void load_shouldReadSpawnAttributes() {
            final RaidBossSpawn expected = RaidBossSpawn.builder()
                    .npcId(25001)
                    .spawnPoint(SpawnPoint.builder()
                            .x(-54416)
                            .y(146480)
                            .z(-2887)
                            .heading(0)
                            .build())
                    .respawnDelay(86400)
                    .respawnRandom(43200)
                    .build();

            final RaidBossSpawn actual = DATA.getSpawn(25001);

            assertThat(actual).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "29030, 189964, -116820, -1624",
            "29033, 193260, -116820, -1444",
            "29036, 189388, -109476, -1064",
            "29037, 192156, -108980, -1060"
        })
        void load_shouldBringEachFenrilHoundBackAfterSevenDays(int npcId, int x, int y, int z) {
            final RaidBossSpawn expected = RaidBossSpawn.builder()
                    .npcId(npcId)
                    .spawnPoint(SpawnPoint.builder().x(x).y(y).z(z).heading(0).build())
                    .respawnDelay(604800)
                    .respawnRandom(0)
                    .build();

            assertThat(DATA.getSpawn(npcId)).isEqualTo(expected);
        }
    }

    /** {@code SpawnData} leaves out a raid boss without a word: such a row brings nobody. */
    @Nested
    class OrdinarySpawns {

        @Test
        void spawnFiles_shouldNameNoRaidBoss() {
            final Set<Integer> raidBosses = new HashSet<>();
            forEachNpc("data/stats/npcs", npc -> {
                if (npc.getAttribute("type").equals("RaidBoss")) {
                    raidBosses.add(Integer.valueOf(npc.getAttribute("id")));
                }
            });
            final Set<Integer> spawned = new TreeSet<>();
            forEachNpc("data/spawns", npc -> spawned.add(Integer.valueOf(npc.getAttribute("id"))));

            assertThat(raidBosses).as("raid bosses of the datapack").isNotEmpty();
            assertThat(spawned).as("NPCs of the spawn files").isNotEmpty().doesNotContainAnyElementsOf(raidBosses);
        }

        private static void forEachNpc(String directory, Consumer<Element> action) {
            new IXmlReader() {
                @Override
                public void load() {
                    parseDatapackDirectory(directory, true);
                }

                @Override
                public void parseDocument(Document document, File file) {
                    final NodeList npcs = document.getElementsByTagName("npc");
                    for (int i = 0; i < npcs.getLength(); i++) {
                        action.accept((Element) npcs.item(i));
                    }
                }
            }.load();
        }
    }
}
