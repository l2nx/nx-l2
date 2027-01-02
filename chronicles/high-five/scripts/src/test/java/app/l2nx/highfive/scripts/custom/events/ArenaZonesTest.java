/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.form.ZoneForms;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.Builder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The zones of the datapack in which the games of the arena are played. */
class ArenaZonesTest {
    private static final Map<Integer, Zone> ZONES = read("pvp", "peace", "ctf_event_zone");

    @Builder(toBuilder = true)
    private record Zone(String name, String type, ZoneForm form) {}

    @ParameterizedTest(name = "{1} is {0}")
    @CsvSource({
        "200138, colosseum_battle1, ArenaZone, 149500, 46000, -3400",
        "200139, colosseum_battle2, ArenaZone, 149500, 47500, -3400",
        "200140, colosseum_battle3, ArenaZone, 149500, 46660, -3414",
        "200141, colosseum_peace1, PeaceZone, 147447, 46722, -3416",
        "200142, colosseum_peace2, PeaceZone, 151536, 46722, -3416",
        "200143, blue_team_spawn, ArenaZone, 147447, 46722, -3416",
        "200144, red_team_spawn, ArenaZone, 151536, 46722, -3416"
    })
    void zone_shouldBeAroundItsPlaceInTheColiseum(int id, String name, String type, int x, int y, int z) {
        final Zone zone = ZONES.get(id);

        assertThat(zone).isNotNull();
        assertThat(zone.name()).isEqualTo(name);
        assertThat(zone.type()).isEqualTo(type);
        assertThat(zone.form().isInsideZone(x, y, z)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"200141, 147450, 46913", "200142, 151545, 46528"})
    void base_shouldHoldTheManagerOfItsTeam(int base, int x, int y) {
        assertThat(ZONES.get(base).form().isInsideZone(x, y, -3400)).isTrue();
    }

    /** Who gets up there stands in the own base, whichever point is drawn. */
    @ParameterizedTest
    @CsvSource({"200141, 147336, 147559, 46559, 46879", "200142, 151424, 151648, 46561, 46880"})
    void spawnOfATeam_shouldLieInItsBase(int base, int west, int east, int north, int south) {
        for (int x : new int[] {west, east}) {
            for (int y : new int[] {north, south}) {
                assertThat(ZONES.get(base).form().isInsideZone(x, y, -3400)).isTrue();
            }
        }
    }

    private static Map<Integer, Zone> read(String... files) {
        final Map<Integer, Zone> zones = new HashMap<>();
        new IXmlReader() {
            @Override
            public void load() {
                for (String file : files) {
                    parseDatapackFile("data/zones/" + file + ".xml");
                }
            }

            @Override
            public void parseDocument(Document document, File file) {
                final NodeList read = document.getElementsByTagName("zone");
                for (int i = 0; i < read.getLength(); i++) {
                    final Element zone = (Element) read.item(i);
                    if (!zone.getAttribute("id").isEmpty()) {
                        zones.put(
                                Integer.parseInt(zone.getAttribute("id")),
                                Zone.builder()
                                        .name(zone.getAttribute("name"))
                                        .type(zone.getAttribute("type"))
                                        .form(ZoneForms.read(zone))
                                        .build());
                    }
                }
            }
        }.load();
        return zones;
    }
}
