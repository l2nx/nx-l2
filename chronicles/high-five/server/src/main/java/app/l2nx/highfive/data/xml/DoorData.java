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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Loads doors.
 * @author JIV, GodKratos, UnAfraid
 */
@Slf4j
public class DoorData implements IXmlReader {
    private Map<String, Set<Integer>> groups = Map.of();
    private Map<Integer, Door> doors = Map.of();
    private Map<Integer, StatSet> templates = Map.of();
    private Map<String, Set<Integer>> loadingGroups;
    private Map<Integer, Door> loadingDoors;
    private Map<Integer, StatSet> loadingTemplates;

    protected DoorData() {
        load();
    }

    @Override
    public void load() {
        loadingGroups = new HashMap<>();
        loadingDoors = new HashMap<>();
        loadingTemplates = new HashMap<>();
        parseDatapackFile("data/Doors.xml");
        final Map<String, Set<Integer>> loadedGroups = new HashMap<>();
        loadingGroups.forEach((name, doorIds) -> loadedGroups.put(name, Collections.unmodifiableSet(doorIds)));
        groups = Collections.unmodifiableMap(loadedGroups);
        doors = Collections.unmodifiableMap(loadingDoors);
        templates = Collections.unmodifiableMap(loadingTemplates);
        loadingGroups = null;
        loadingDoors = null;
        loadingTemplates = null;
        log.info("Loaded {} doors.", doors.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node a = document.getFirstChild(); a != null; a = a.getNextSibling()) {
            if ("list".equalsIgnoreCase(a.getNodeName())) {
                for (Node b = a.getFirstChild(); b != null; b = b.getNextSibling()) {
                    if ("door".equalsIgnoreCase(b.getNodeName())) {
                        final NamedNodeMap attrs = b.getAttributes();
                        final StatSet set = new StatSet();
                        set.set("baseHpMax", 1); // Avoid doors without HP value created dead due to default value 0 in
                        // CreatureTemplate.
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        makeDoor(set);
                        loadingTemplates.put(set.getInt("id"), set);
                    }
                }
            }
        }
    }

    public void insertCollisionData(StatSet set) {
        int posX;
        int posY;
        int nodeX;
        int nodeY;
        int height;
        height = set.getInt("height");
        String[] pos = set.getString("node1").split(",");
        nodeX = Integer.parseInt(pos[0]);
        nodeY = Integer.parseInt(pos[1]);
        pos = set.getString("node2").split(",");
        posX = Integer.parseInt(pos[0]);
        posY = Integer.parseInt(pos[1]);
        int collisionRadius =
                Math.min(Math.abs(nodeX - posX), Math.abs(nodeY - posY)); // (max) radius for movement checks
        if (collisionRadius < 20) {
            collisionRadius = 20;
        }

        set.set("collisionRadius", collisionRadius);
        set.set("collisionHeight", height);
    }

    /**
     * @param set
     */
    private void makeDoor(StatSet set) {
        insertCollisionData(set);
        final DoorTemplate template = new DoorTemplate(set);
        final Door door = new Door(template);
        Health.setHp(door, door.getMaxHp());
        door.spawnMe(template.getX(), template.getY(), template.getZ());
        loadingDoors.put(door.getId(), door);
        if (template.getGroupName() != null) {
            loadingGroups
                    .computeIfAbsent(template.getGroupName(), name -> new HashSet<>())
                    .add(door.getId());
        }
    }

    public StatSet getDoorTemplate(int doorId) {
        return templates.get(doorId);
    }

    public Door getDoor(int doorId) {
        return doors.get(doorId);
    }

    public Set<Integer> getDoorsByGroup(String groupName) {
        return groups.get(groupName);
    }

    public Collection<Door> getDoors() {
        return doors.values();
    }

    public boolean checkIfDoorsBetween(Location start, Location end, int instanceId) {
        return checkIfDoorsBetween(
                start.getX(), start.getY(), start.getZ(), end.getX(), end.getY(), end.getZ(), instanceId);
    }

    public boolean checkIfDoorsBetween(int x, int y, int z, int tx, int ty, int tz, int instanceId) {
        return checkIfDoorsBetween(x, y, z, tx, ty, tz, instanceId, false);
    }

    public boolean checkIfDoorsBetween(
            int x, int y, int z, int tx, int ty, int tz, int instanceId, boolean doubleFaceCheck) {
        if (instanceId < 1) {
            final WorldRegion region = World.findRegion(x, y, z);
            return (region != null)
                    && region.anyDoor(door -> blocks(door, x, y, z, tx, ty, tz, instanceId, doubleFaceCheck));
        }

        final Instance instance = InstanceManager.getInstance().getInstance(instanceId);
        if (instance == null) {
            return false;
        }

        return instance.anyDoor(door -> blocks(door, x, y, z, tx, ty, tz, instanceId, doubleFaceCheck));
    }

    private boolean blocks(
            Door doorInst, int x, int y, int z, int tx, int ty, int tz, int instanceId, boolean doubleFaceCheck) {
        if ((instanceId != doorInst.getInstanceId())
                || doorInst.isDead()
                || doorInst.isOpen()
                || !doorInst.checkCollision()
                || (doorInst.getX(0) == 0)) {
            return false;
        }

        boolean intersectFace = false;
        for (int i = 0; i < 4; i++) {
            final int j = (i + 1) < 4 ? i + 1 : 0;

            // Zero denominator: the segments are parallel.
            final int denominator = ((ty - y) * (doorInst.getX(i) - doorInst.getX(j)))
                    - ((tx - x) * (doorInst.getY(i) - doorInst.getY(j)));
            if (denominator == 0) {
                continue;
            }

            // A multiplier outside [0, 1] means the segments don't intersect.
            final float multiplier1 = (float) (((doorInst.getX(j) - doorInst.getX(i)) * (y - doorInst.getY(i)))
                            - ((doorInst.getY(j) - doorInst.getY(i)) * (x - doorInst.getX(i))))
                    / denominator;
            final float multiplier2 =
                    (float) (((tx - x) * (y - doorInst.getY(i))) - ((ty - y) * (x - doorInst.getX(i)))) / denominator;
            if ((multiplier1 >= 0) && (multiplier1 <= 1) && (multiplier2 >= 0) && (multiplier2 <= 1)) {
                final int intersectZ = Math.round(z + (multiplier1 * (tz - z)));

                if ((intersectZ > doorInst.getZMin()) && (intersectZ < doorInst.getZMax())) {
                    if (!doubleFaceCheck || intersectFace) {
                        return true;
                    }

                    intersectFace = true;
                }
            }
        }

        return false;
    }

    public static DoorData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DoorData INSTANCE = new DoorData();
    }
}
