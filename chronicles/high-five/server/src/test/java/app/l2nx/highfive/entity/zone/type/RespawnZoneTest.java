/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class RespawnZoneTest {
    @Test
    void zonesOfTheDatapack_shouldGiveEveryPlaceTheTownsOfOneZone_whateverTheirOrder() throws Exception {
        final List<Zone> zones = zonesOfTheDatapack();
        final List<String> disputed = new ArrayList<>();
        for (int i = 0; i < zones.size(); i++) {
            for (Zone other : zones.subList(i + 1, zones.size())) {
                final Zone zone = zones.get(i);
                if (!zone.towns().equals(other.towns()) && zone.sharesAPlaceWith(other)) {
                    disputed.add(zone.name() + " | " + other.name());
                }
            }
        }

        assertThat(zones).hasSizeGreaterThan(100);
        assertThat(disputed).isEmpty();
    }

    private static List<Zone> zonesOfTheDatapack() throws Exception {
        final NodeList found = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(Path.of("data/zones/respawn.xml").toFile())
                .getElementsByTagName("zone");
        final List<Zone> zones = new ArrayList<>();
        for (int i = 0; i < found.getLength(); i++) {
            zones.add(Zone.of((Element) found.item(i)));
        }
        return zones;
    }

    /** @param towns by race */
    private record Zone(String name, Polygon border, ZoneNPoly form, Map<String, String> towns) {
        static Zone of(Element zone) {
            assertThat(zone.getAttribute("shape")).isEqualTo("NPoly");
            final Polygon border = new Polygon();
            final NodeList nodes = zone.getElementsByTagName("node");
            for (int i = 0; i < nodes.getLength(); i++) {
                final Element node = (Element) nodes.item(i);
                border.addPoint(number(node, "X"), number(node, "Y"));
            }

            final Map<String, String> towns = new HashMap<>();
            final NodeList races = zone.getElementsByTagName("race");
            for (int i = 0; i < races.getLength(); i++) {
                final Element race = (Element) races.item(i);
                towns.put(race.getAttribute("name"), race.getAttribute("point"));
            }

            final ZoneNPoly form = new ZoneNPoly(
                    Arrays.copyOf(border.xpoints, border.npoints),
                    Arrays.copyOf(border.ypoints, border.npoints),
                    number(zone, "minZ"),
                    number(zone, "maxZ"));
            return new Zone(zone.getAttribute("name"), border, form, towns);
        }

        private static int number(Element element, String attribute) {
            return Integer.parseInt(element.getAttribute(attribute));
        }

        boolean sharesAPlaceWith(Zone other) {
            final int bottom = Math.max(form.getLowZ(), other.form.getLowZ());
            if (bottom > Math.min(form.getHighZ(), other.form.getHighZ())) {
                return false;
            }

            final Area common = new Area(border);
            common.intersect(new Area(other.border));
            // Borders that only touch leave a sliver without a whole coordinate, and nobody stands between two.
            final Rectangle bounds = common.getBounds();
            for (int x = bounds.x; x <= (bounds.x + bounds.width); x++) {
                for (int y = bounds.y; y <= (bounds.y + bounds.height); y++) {
                    if (form.isInsideZone(x, y, bottom) && other.form.isInsideZone(x, y, bottom)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
