/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.data;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * @author Mobius
 */
@SingleWriter
public class SpawnTable {
    // A set is removed when its last spawn goes, so every set held is non-empty.
    private final Int2ObjectMap<Set<Spawn>> spawnTable = new Int2ObjectOpenHashMap<>();

    protected SpawnTable() {}

    public List<Spawn> getSpawns(int npcId) {
        WorldPartition.assertOwner();
        final Set<Spawn> spawns = spawnTable.get(npcId);
        return spawns == null ? List.of() : List.copyOf(spawns);
    }

    /**
     * Gets the count of spawns for the specified NPC ID.
     * @param npcId the ID of the NPC to get the spawn count for.
     * @return the number of spawns associated with the given NPC ID.
     */
    public int getSpawnCount(int npcId) {
        WorldPartition.assertOwner();
        final Set<Spawn> spawns = spawnTable.get(npcId);
        return spawns == null ? 0 : spawns.size();
    }

    /**
     * Retrieves any spawn for the specified NPC ID.
     * @param npcId the ID of the NPC to get a spawn for.
     * @return a spawn associated with the given NPC ID, or {@code null} if none are present.
     */
    public Spawn getAnySpawn(int npcId) {
        WorldPartition.assertOwner();
        final Set<Spawn> spawns = spawnTable.get(npcId);
        return spawns == null ? null : spawns.iterator().next();
    }

    /**
     * Adds a spawn to the spawn table.<br>
     * If the spawn set for the specified NPC ID does not exist, a new set is created and the spawn is added to it.
     * @param spawn the NPC spawn to add.
     */
    public void addSpawn(Spawn spawn) {
        WorldPartition.assertOwner();
        spawnTable.computeIfAbsent(spawn.getId(), _ -> new LinkedHashSet<>(1)).add(spawn);
    }

    /**
     * Removes a spawn from the spawn table.<br>
     * If the spawn set becomes empty after removal, the set itself is also removed from the table.
     * @param spawn the NPC spawn to remove.
     */
    public void removeSpawn(Spawn spawn) {
        WorldPartition.assertOwner();
        final Set<Spawn> set = spawnTable.get(spawn.getId());
        if (set != null) {
            set.remove(spawn);
            if (set.isEmpty()) {
                spawnTable.remove(spawn.getId());
            }
        }
    }

    public void removeGroupSpawns() {
        WorldPartition.assertOwner();
        for (Set<Spawn> spawns : spawnTable.values()) {
            spawns.removeIf(spawn -> spawn.getGroup() != null);
        }
        spawnTable.values().removeIf(Set::isEmpty);
    }

    public static SpawnTable getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SpawnTable INSTANCE = new SpawnTable();
    }
}
