/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.RiftRoomTemplate;
import app.l2nx.highfive.data.holders.RiftSpawn;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

@Slf4j
public class DimensionalRiftData implements IXmlReader {

    private Map<Integer, Map<Integer, RiftRoomTemplate>> rooms = Map.of();

    protected DimensionalRiftData() {
        load();
    }

    @Override
    public void load() {
        parseDatapackFile("data/DimensionalRift.xml");
        log.info("Loaded {} rift areas with {} rooms.", rooms.size(), getRooms().size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        final Map<Integer, Map<Integer, RiftRoomTemplate>> areas = new TreeMap<>();
        forEach(
                document,
                "rift",
                riftNode -> forEach(riftNode, "area", areaNode -> {
                    final int type = parseInteger(areaNode.getAttributes(), "type");
                    final Map<Integer, RiftRoomTemplate> areaRooms = new TreeMap<>();
                    forEach(areaNode, "room", roomNode -> {
                        final List<RiftSpawn> spawns = new ArrayList<>();
                        forEach(
                                roomNode,
                                "spawn",
                                spawnNode -> spawns.add(RiftSpawn.of(new StatSet(parseAttributes(spawnNode)))));
                        final StatSet attributes = new StatSet(parseAttributes(roomNode));
                        requirePlace(type, attributes);
                        final RiftRoomTemplate room = RiftRoomTemplate.of(type, attributes, spawns);
                        putOnce(areaRooms, room.id(), room);
                    });
                    putOnce(areas, type, Collections.unmodifiableMap(areaRooms));
                }));
        // Whoever enters the world is looked for in the waiting room (0) and in the rift zone (1).
        final Map<Integer, RiftRoomTemplate> entrance = areas.getOrDefault(0, Map.of());
        for (int roomId = 0; roomId <= 1; roomId++) {
            if (!entrance.containsKey(roomId)) {
                throw new IllegalArgumentException("area 0 has no room " + roomId);
            }
        }
        rooms = Collections.unmodifiableMap(areas);
    }

    /** Players are sent to every room but the rift zone (area 0, room 1). */
    private static void requirePlace(int type, StatSet room) {
        final int id = room.getInt("id");
        final long numbers = Stream.of("teleportX", "teleportY", "teleportZ")
                .filter(room::contains)
                .count();
        final boolean riftZone = (type == 0) && (id == 1);
        if ((numbers != 3) && !(riftZone && (numbers == 0))) {
            throw new IllegalArgumentException("area " + type + " room " + id
                    + " has no place to arrive: teleportX, teleportY and teleportZ belong together");
        }
    }

    public List<RiftRoomTemplate> getRooms() {
        return rooms.values().stream()
                .flatMap(areaRooms -> areaRooms.values().stream())
                .toList();
    }

    public RiftRoomTemplate getRoom(int type, int roomId) {
        final Map<Integer, RiftRoomTemplate> areaRooms = rooms.get(type);
        return areaRooms != null ? areaRooms.get(roomId) : null;
    }

    public static DimensionalRiftData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DimensionalRiftData INSTANCE = new DimensionalRiftData();
    }
}
