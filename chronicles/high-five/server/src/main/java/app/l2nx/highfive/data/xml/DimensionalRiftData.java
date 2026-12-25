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
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

@Slf4j
public class DimensionalRiftData implements IXmlReader {

    private Map<Integer, Map<Integer, RiftRoomTemplate>> rooms = Map.of();
    private Map<Integer, Map<Integer, RiftRoomTemplate>> loadingRooms;

    protected DimensionalRiftData() {
        load();
    }

    @Override
    public void load() {
        loadingRooms = new TreeMap<>();
        parseDatapackFile("data/DimensionalRift.xml");
        rooms = Collections.unmodifiableMap(loadingRooms);
        loadingRooms = null;
        log.info("Loaded {} rift areas with {} rooms.", rooms.size(), getRooms().size());
    }

    @Override
    public void parseDocument(Document document, File file) {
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
                        final RiftRoomTemplate room =
                                RiftRoomTemplate.of(type, new StatSet(parseAttributes(roomNode)), spawns);
                        putOnce(areaRooms, room.id(), room);
                    });
                    putOnce(loadingRooms, type, Collections.unmodifiableMap(areaRooms));
                }));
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
