/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.File;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class LandingZonesTest {
    private static final Map<String, List<Corner>> ZONES = read();

    /** The file holds the landing places of the base twice. */
    @Test
    void corners_shouldBeThoseOfTheSecondCopy_forTheFirstZoneOfTheKeucereusBase() {
        final List<Corner> actual = ZONES.get("14_25_keucereus alliance base_1");

        assertThat(actual).isNotEmpty().isEqualTo(ZONES.get("14_25_keucereus alliance base_7"));
    }

    @Test
    void corners_shouldLieCloseTogether_forEveryLandingZone() {
        assertThat(ZONES).isNotEmpty().allSatisfy((_, corners) -> {
            assertThat(length(corners, Corner::x)).as("along X").isLessThan(5_000);
            assertThat(length(corners, Corner::y)).as("along Y").isLessThan(5_000);
        });
    }

    private static int length(List<Corner> corners, ToIntFunction<Corner> axis) {
        final IntSummaryStatistics range = corners.stream().mapToInt(axis).summaryStatistics();
        return range.getMax() - range.getMin();
    }

    private static Map<String, List<Corner>> read() {
        final Map<String, List<Corner>> zones = new LinkedHashMap<>();
        new IXmlReader() {
            @Override
            public void load() {
                parseDatapackFile("data/zones/landing.xml");
            }

            @Override
            public void parseDocument(Document document, File file) {
                final NodeList read = document.getElementsByTagName("zone");
                for (int i = 0; i < read.getLength(); i++) {
                    final Element zone = (Element) read.item(i);
                    zones.put(zone.getAttribute("name"), cornersOf(zone));
                }
            }
        }.load();
        return zones;
    }

    private static List<Corner> cornersOf(Element zone) {
        final NodeList nodes = zone.getElementsByTagName("node");
        final List<Corner> corners = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            final Element node = (Element) nodes.item(i);
            corners.add(new Corner(Integer.parseInt(node.getAttribute("X")), Integer.parseInt(node.getAttribute("Y"))));
        }
        return corners;
    }

    private record Corner(int x, int y) {}
}
