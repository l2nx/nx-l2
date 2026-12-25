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
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.npc.MonsterSettings;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class DecayTaskManager implements Runnable {
    private final DueInTurns<Creature> corpses = new DueInTurns<>(Creature::onDecay);

    protected DecayTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        corpses.run();
    }

    public void add(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return;
        }

        long delay;
        final MonsterSettings.Corpse corpse = GameSettings.MONSTER.get().corpse();
        if (creature.getTemplate() instanceof NpcTemplate) {
            delay = ((NpcTemplate) creature.getTemplate()).getCorpseTime();
        } else {
            delay = corpse.time().toSeconds();
        }

        if (creature.isAttackable()
                && (creature.asAttackable().isSpoiled()
                        || creature.asAttackable().isSeeded())) {
            delay += corpse.spoiledLonger().toSeconds();
        }

        if (creature instanceof Player player) {
            if (OfflinePlays.isOn(player) && OfflinePlayConfig.OFFLINE_PLAY_LOGOUT_ON_DEATH) {
                delay = 10; // 10 seconds
            } else if (GameSettings.DEATH.get().disconnectsAfterAnHour()) {
                delay = 3600; // 1 hour
            }
        }

        add(creature, Duration.ofSeconds(delay));
    }

    public void add(Creature creature, Duration delay) {
        WorldPartition.assertOwner();
        corpses.put(creature, ClockBridge.gameMillis() + delay.toMillis());
    }

    public void cancel(Creature creature) {
        WorldPartition.assertOwner();
        corpses.cancel(creature);
    }

    /**
     * Returns {@code Long.MAX_VALUE} when no decay is scheduled.
     */
    public long getRemainingTime(Creature creature) {
        WorldPartition.assertOwner();
        final long time = corpses.timeOf(creature);
        return time == DueInTurns.NEVER ? Long.MAX_VALUE : time - ClockBridge.gameMillis();
    }

    public static DecayTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DecayTaskManager INSTANCE = new DecayTaskManager();
    }
}
