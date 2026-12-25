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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundTrust;

import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.xml.sax.SAXParseException;

/**
 * What the death of each inhabitant is worth, from the file beside the pages of the island. A mistake in it stops the start.
 *
 * @author Zoey76
 */
class TrustPoints implements IXmlReader {
    private final Map<Integer, Points> points = new HashMap<>();

    /**
     * @param amount negative for a loss
     * @param from the first level at which it counts
     * @param to the last one
     * @param least it counts only while there is more trust than this, 0 for always
     */
    record Points(int amount, int from, int to, int least) {
        boolean countAt(int level, long trust) {
            return (level >= from) && (level <= to) && ((least == 0) || (trust > least));
        }
    }

    TrustPoints() {
        load();
    }

    Map<Integer, Points> byNpc() {
        return points;
    }

    @Override
    public void load() {
        parseDatapackFile("data/scripts/ai/areas/Hellbound/hellboundTrustPoints.xml");
    }

    @Override
    public boolean refusesBadFiles() {
        return true;
    }

    @Override
    public void onSchemaError(File file, SAXParseException error) {
        throw new IllegalArgumentException("line " + error.getLineNumber() + ": " + error.getMessage(), error);
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                list -> forEach(list, "npc", npc -> {
                    final NamedNodeMap of = npc.getAttributes();
                    points.put(
                            parseInteger(of, "id"),
                            new Points(
                                    parseInteger(of, "points"),
                                    parseInteger(of, "minHellboundLvl"),
                                    parseInteger(of, "maxHellboundLvl"),
                                    parseInteger(of, "lowestTrustLimit", 0)));
                }));
    }
}
