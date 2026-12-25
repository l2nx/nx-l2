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
package app.l2nx.highfive.hellbound;

import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.spawns.Spawn;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXParseException;

/**
 * Who lives on the island at which of its levels, from the datapack. An island without its inhabitants is no island: a mistake in the file
 * stops the start.
 *
 * @author Zoey76
 */
class HellboundSpawns implements IXmlReader {
    private static final int FOREVER = 100;

    private final List<Inhabitant> inhabitants = new ArrayList<>();

    /** @param to the last level at which it lives there */
    record Inhabitant(Spawn spawn, int from, int to) {
        boolean livesAt(int level) {
            return (level >= from) && (level <= to);
        }
    }

    /** The spawns are known to the world from now on, nobody has come yet. */
    List<Inhabitant> read() {
        load();
        return List.copyOf(inhabitants);
    }

    @Override
    public void load() {
        parseDatapackFile("data/HellboundSpawns.xml");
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
        forEach(document, "list", list -> forEach(list, "npc", npc -> inhabitants.add(inhabitantOf(npc))));
    }

    private Inhabitant inhabitantOf(Node npc) {
        final Spawn spawn = spawnOf(parseInteger(npc.getAttributes(), "id"));
        spawn.setAmount(1);
        final int[] levels = {1, FOREVER};
        forEach(npc, "location", place -> spawn.setLocation(placeOf(place.getAttributes())));
        forEach(
                npc,
                "respawn",
                respawn -> spawn.setRespawnDelay(
                        parseInteger(respawn.getAttributes(), "delay"),
                        parseInteger(respawn.getAttributes(), "randomInterval", 1)));
        forEach(npc, "hellboundLevel", level -> {
            levels[0] = parseInteger(level.getAttributes(), "min", 1);
            levels[1] = parseInteger(level.getAttributes(), "max", FOREVER);
        });
        SpawnTable.getInstance().addSpawn(spawn);
        return new Inhabitant(spawn, levels[0], levels[1]);
    }

    private static Spawn spawnOf(int npcId) {
        if (NpcData.getInstance().getTemplate(npcId) == null) {
            throw new IllegalArgumentException("there is no NPC " + npcId);
        }
        try {
            return new Spawn(npcId);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("the NPC " + npcId + " has no class", e);
        }
    }

    private Location placeOf(NamedNodeMap place) {
        return new Location(
                parseInteger(place, "x"),
                parseInteger(place, "y"),
                parseInteger(place, "z"),
                parseInteger(place, "heading", 0));
    }
}
