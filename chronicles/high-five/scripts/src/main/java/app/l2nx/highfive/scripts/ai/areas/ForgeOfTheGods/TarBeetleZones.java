/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.util.PolygonTerritory;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * Reads where the beetles hide.
 *
 * @author malyelfik
 */
final class TarBeetleZones implements IXmlReader {
    private final List<TarBeetleZone> zones = new ArrayList<>();

    static List<TarBeetleZone> readAll() {
        final TarBeetleZones reader = new TarBeetleZones();
        reader.load();
        return List.copyOf(reader.zones);
    }

    @Override
    public void load() {
        parseDatapackFile("data/scripts/ai/areas/ForgeOfTheGods/tar_beetle.xml");
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document.getDocumentElement(), "spawnZone", zone -> {
            final List<TarPit> pits = new ArrayList<>();
            forEach(zone, "zone", pit -> pits.add(pitOf(pit)));
            zones.add(TarBeetleZone.builder()
                    .mostBeetles(required(zone, "maxNpcCount"))
                    .pits(pits)
                    .build());
        });
    }

    private TarPit pitOf(Node node) {
        final List<PolygonTerritory> banned = new ArrayList<>();
        forEach(node, "bannedZone", without -> banned.add(territoryOf(without)));
        return new TarPit(territoryOf(node), banned);
    }

    private PolygonTerritory territoryOf(Node node) {
        final int minZ = required(node, "minZ");
        final int maxZ = required(node, "maxZ");
        final PolygonTerritory territory = new PolygonTerritory(1);
        forEach(node, "point", point -> territory.add(required(point, "x"), required(point, "y"), minZ, maxZ, 0));
        return territory;
    }

    // The reader only warns about a file that breaks its schema, so a number the schema requires may still be absent.
    private int required(Node node, String number) {
        final Integer value = parseInteger(node.getAttributes(), number);
        if (value == null) {
            throw new IllegalArgumentException(placeOf(node) + " has no " + number);
        }
        return value;
    }

    /** Nothing in this file has a name: a place is told by its number among those of its kind, up to the root. */
    private static String placeOf(Node node) {
        int number = 1;
        for (Node before = node.getPreviousSibling(); before != null; before = before.getPreviousSibling()) {
            if (node.getNodeName().equalsIgnoreCase(before.getNodeName())) {
                number++;
            }
        }
        final String place = node.getNodeName() + " " + number;
        final Node parent = node.getParentNode();
        return parent == node.getOwnerDocument().getDocumentElement() ? place : place + " of " + placeOf(parent);
    }
}
