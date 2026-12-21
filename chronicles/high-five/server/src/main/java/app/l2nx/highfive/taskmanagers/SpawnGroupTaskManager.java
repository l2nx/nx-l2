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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

/**
 * Materializes pending spawn group replacements whose units were reserved on death.
 * <br>Pending replacements are kept by identity: one entry can have several pending.
 * @author Altur
 */
@SingleWriter
public class SpawnGroupTaskManager implements Runnable {
    private final ReferenceLinkedOpenHashSet<PendingGroupSpawn> pendingSpawns = new ReferenceLinkedOpenHashSet<>();

    protected SpawnGroupTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (pendingSpawns.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.gameMillis();
        try (ScratchBuffers.Snapshot<PendingGroupSpawn> pending = ScratchBuffers.snapshot(pendingSpawns)) {
            for (PendingGroupSpawn spawn : pending) {
                if ((currentTime > spawn.time) && pendingSpawns.remove(spawn)) {
                    spawn.group.spawnUnits(spawn.entry, 1);
                }
            }
        }
    }

    public void add(SpawnGroup group, SpawnGroupEntry entry, long time) {
        WorldPartition.assertOwner();
        pendingSpawns.add(new PendingGroupSpawn(group, entry, time));
    }

    public void clear() {
        WorldPartition.assertOwner();
        pendingSpawns.clear();
    }

    private static class PendingGroupSpawn {
        final SpawnGroup group;
        final SpawnGroupEntry entry;
        final long time;

        PendingGroupSpawn(SpawnGroup group, SpawnGroupEntry entry, long time) {
            this.group = group;
            this.entry = entry;
            this.time = time;
        }
    }

    public static SpawnGroupTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SpawnGroupTaskManager INSTANCE = new SpawnGroupTaskManager();
    }
}
