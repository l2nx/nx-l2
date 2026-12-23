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
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class DecayTaskManager implements Runnable {
    private final Object2LongLinkedOpenHashMap<Creature> decaySchedules = new Object2LongLinkedOpenHashMap<>();

    protected DecayTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (decaySchedules.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.gameMillis();
        // Removed before the decay, so a decay the creature schedules again stays.
        try (ScratchBuffers.Snapshot<Creature> creatures = ScratchBuffers.snapshot(decaySchedules.keySet())) {
            for (Creature creature : creatures) {
                if (currentTime > decaySchedules.getOrDefault(creature, Long.MAX_VALUE)) {
                    decaySchedules.removeLong(creature);
                    creature.onDecay();
                }
            }
        }
    }

    public void add(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return;
        }

        long delay;
        if (creature.getTemplate() instanceof NpcTemplate) {
            delay = ((NpcTemplate) creature.getTemplate()).getCorpseTime();
        } else {
            delay = NpcConfig.DEFAULT_CORPSE_TIME;
        }

        if (creature.isAttackable()
                && (creature.asAttackable().isSpoiled()
                        || creature.asAttackable().isSeeded())) {
            delay += NpcConfig.SPOILED_CORPSE_EXTEND_TIME;
        }

        if (creature instanceof Player player) {
            if (player.isOfflinePlay() && OfflinePlayConfig.OFFLINE_PLAY_LOGOUT_ON_DEATH) {
                delay = 10; // 10 seconds
            } else if (PlayerConfig.DISCONNECT_AFTER_DEATH) {
                delay = 3600; // 1 hour
            }
        }

        add(creature, Duration.ofSeconds(delay));
    }

    public void add(Creature creature, Duration delay) {
        WorldPartition.assertOwner();
        decaySchedules.put(creature, ClockBridge.gameMillis() + delay.toMillis());
    }

    public void cancel(Creature creature) {
        WorldPartition.assertOwner();
        decaySchedules.removeLong(creature);
    }

    /**
     * Returns {@code Long.MAX_VALUE} when no decay is scheduled.
     */
    public long getRemainingTime(Creature creature) {
        WorldPartition.assertOwner();
        return decaySchedules.containsKey(creature)
                ? decaySchedules.getLong(creature) - ClockBridge.gameMillis()
                : Long.MAX_VALUE;
    }

    @Override
    public String toString() {
        final StringBuilder ret = new StringBuilder();
        ret.append("============= DecayTask Manager Report ============");
        ret.append(System.lineSeparator());
        ret.append("Tasks count: ");
        ret.append(decaySchedules.size());
        ret.append(System.lineSeparator());
        ret.append("Tasks dump:");
        ret.append(System.lineSeparator());

        final long time = ClockBridge.gameMillis();
        for (Object2LongMap.Entry<Creature> entry : decaySchedules.object2LongEntrySet()) {
            ret.append("Class/Name: ");
            ret.append(entry.getKey().getClass().getSimpleName());
            ret.append('/');
            ret.append(entry.getKey().getName());
            ret.append(" decay timer: ");
            ret.append(entry.getLongValue() - time);
            ret.append(System.lineSeparator());
        }

        return ret.toString();
    }

    public static DecayTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DecayTaskManager INSTANCE = new DecayTaskManager();
    }
}
