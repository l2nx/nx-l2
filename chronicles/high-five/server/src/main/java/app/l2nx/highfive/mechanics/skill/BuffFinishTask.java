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
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class BuffFinishTask {
    private static final long PERIOD_MILLIS = 1000;

    private final ObjectLinkedOpenHashSet<BuffInfo> buffInfos = new ObjectLinkedOpenHashSet<>();
    private ScheduledFuture<?> task = null;
    private boolean stopped = false;

    public void removeBuffInfo(BuffInfo info) {
        WorldPartition.assertOwner();
        buffInfos.remove(info);
        if (buffInfos.isEmpty()) {
            cancel();
        }
    }

    public void addBuffInfo(BuffInfo info) {
        WorldPartition.assertOwner();
        buffInfos.add(info);
        if (!stopped) {
            schedule();
        }
    }

    public void start() {
        WorldPartition.assertOwner();
        stopped = false;
        if (!buffInfos.isEmpty()) {
            schedule();
        }
    }

    public void stop() {
        WorldPartition.assertOwner();
        stopped = true;
        cancel();
    }

    private void schedule() {
        if (task == null) {
            task = WorldPartition.loop().scheduleAtFixedRate(this::endExpired, 0, PERIOD_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    private void cancel() {
        if (task != null) {
            task.cancel(false);
            task = null;
        }
    }

    // Ending a buff may add or remove buffs here, so each end runs as its own task, not inside this walk.
    private void endExpired() {
        final ObjectIterator<BuffInfo> iterator = buffInfos.iterator();
        while (iterator.hasNext()) {
            final BuffInfo info = iterator.next();
            final Creature effected = info.getEffected();
            if ((effected != null) && info.isExpired()) {
                WorldPartition.loop().execute(() -> effected.getEffectList().remove(SkillFinishType.NORMAL, info));
                iterator.remove();
            }
        }

        if (buffInfos.isEmpty()) {
            cancel();
        }
    }
}
