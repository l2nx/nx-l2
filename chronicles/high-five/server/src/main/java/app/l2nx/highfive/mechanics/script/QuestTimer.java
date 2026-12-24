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
package app.l2nx.highfive.mechanics.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class QuestTimer {
    private final String name;
    private final QuestTimers timers;
    private final Npc npc;
    private final Player player;
    private final boolean repeating;
    private final boolean endsWithNpc;
    private final long time;
    private ScheduledFuture<?> scheduler;

    /** @param endsWithNpc whether the timer goes when the NPC leaves the world */
    QuestTimer(
            QuestTimers timers,
            String name,
            long time,
            Npc npc,
            Player player,
            boolean repeating,
            boolean endsWithNpc) {
        this.timers = timers;
        this.name = name;
        this.time = time;
        this.npc = npc;
        this.player = player;
        this.repeating = repeating;
        this.endsWithNpc = endsWithNpc;

        if ((npc != null) && endsWithNpc) {
            npc.addQuestTimer(this);
        }

        if (player != null) {
            PlayerTimers.add(player, this);
        }
    }

    void schedule() {
        if (repeating) {
            scheduler = WorldPartition.loop()
                    .scheduleAtFixedRate(new ScheduleTimerTask(), time, time, TimeUnit.MILLISECONDS);
        } else {
            scheduler = WorldPartition.loop().schedule(new ScheduleTimerTask(), time, TimeUnit.MILLISECONDS);
        }
    }

    public Npc getNpc() {
        WorldPartition.assertOwner();
        return npc;
    }

    public Player getPlayer() {
        WorldPartition.assertOwner();
        return player;
    }

    public boolean isRepeating() {
        WorldPartition.assertOwner();
        return repeating;
    }

    public void cancel() {
        WorldPartition.assertOwner();
        cancelTask();

        if (npc != null) {
            npc.removeQuestTimer(this);
        }

        if (player != null) {
            PlayerTimers.remove(player, this);
        }
    }

    public void cancelTask() {
        WorldPartition.assertOwner();
        if ((scheduler != null) && !scheduler.isDone() && !scheduler.isCancelled()) {
            scheduler.cancel(false);
            scheduler = null;
        }

        timers.remove(this);
    }

    // No owner check: QuestTimers calls this under its own.
    boolean matches(String name, Npc npc, Player player) {
        return this.name.equals(name) && (this.npc == npc) && (this.player == player);
    }

    public boolean isActive() {
        WorldPartition.assertOwner();
        return (scheduler != null) && !scheduler.isCancelled() && !scheduler.isDone();
    }

    @Override
    public String toString() {
        return name;
    }

    private static boolean isInstanceOpen(Npc npc) {
        final int instance = npc.getInstanceId();
        return (instance == 0) || (InstanceManager.getInstance().getInstance(instance) != null);
    }

    private class ScheduleTimerTask implements Runnable {
        @Override
        public void run() {
            if (scheduler == null) {
                return;
            }

            if (!repeating) {
                cancel();
            }

            if (endsWithNpc || isInstanceOpen(npc)) {
                timers.fire(name, npc, player);
            }
        }
    }
}
