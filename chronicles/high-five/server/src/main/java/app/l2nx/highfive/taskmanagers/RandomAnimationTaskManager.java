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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.npc.NpcSettings;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class RandomAnimationTaskManager implements Runnable {
    private final Object2LongLinkedOpenHashMap<Npc> pendingAnimations = new Object2LongLinkedOpenHashMap<>();

    protected RandomAnimationTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        final long currentTime = ClockBridge.gameMillis();
        try (ScratchBuffers.Snapshot<Npc> npcs = ScratchBuffers.snapshot(pendingAnimations.keySet())) {
            for (Npc npc : npcs) {
                if (currentTime <= pendingAnimations.getOrDefault(npc, Long.MAX_VALUE)) {
                    continue;
                }

                if (npc.isInActiveRegion()
                        && !npc.isDead()
                        && !npc.isInCombat()
                        && !npc.isMoving()
                        && !npc.isStunned()
                        && !npc.isSleeping()
                        && !npc.isParalyzed()) {
                    npc.onRandomAnimation(ClockBridge.random().nextInt(2, 4));
                }

                // An npc the animation removed gets no next one.
                if (pendingAnimations.containsKey(npc)) {
                    pendingAnimations.put(npc, currentTime + getAnimationDelay(npc));
                }
            }
        }
    }

    public void add(Npc npc) {
        WorldPartition.assertOwner();
        if (npc.hasRandomAnimation()) {
            pendingAnimations.putIfAbsent(npc, ClockBridge.gameMillis() + getAnimationDelay(npc));
        }
    }

    private static long getAnimationDelay(Npc npc) {
        final NpcSettings settings = GameSettings.NPC.get();
        final NpcSettings.Idle idle = npc.isAttackable() ? settings.idleMonsters() : settings.idle();
        final long shortest = idle.shortest().toSeconds();
        final long longest = idle.longest().toSeconds();
        return (shortest < longest ? ClockBridge.random().nextLong(shortest, longest + 1) : shortest) * 1000;
    }

    public void remove(Npc npc) {
        WorldPartition.assertOwner();
        pendingAnimations.removeLong(npc);
    }

    public static RandomAnimationTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final RandomAnimationTaskManager INSTANCE = new RandomAnimationTaskManager();
    }
}
