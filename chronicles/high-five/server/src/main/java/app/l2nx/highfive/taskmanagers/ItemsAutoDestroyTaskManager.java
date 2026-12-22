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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class ItemsAutoDestroyTaskManager implements Runnable {
    private final ObjectLinkedOpenHashSet<GroundItem> items = new ObjectLinkedOpenHashSet<>();

    protected ItemsAutoDestroyTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 5000, 5000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (items.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.wallMillis();
        try (ScratchBuffers.Snapshot<GroundItem> dropped = ScratchBuffers.snapshot(items)) {
            for (GroundItem ground : dropped) {
                if (items.contains(ground)) {
                    destroyIfExpired(ground, currentTime);
                }
            }
        }
    }

    private void destroyIfExpired(GroundItem ground, long currentTime) {
        final ItemTemplate template = ground.item().getTemplate();
        final long usualTime = usualTime(template);
        // The settings may have been reloaded since it was added.
        if ((ground.droppedAt() == 0) || !ground.isSpawned() || (usualTime == 0)) {
            items.remove(ground);
            return;
        }

        final long time = template.getAutoDestroyTime() > 0 ? template.getAutoDestroyTime() : usualTime;
        if ((currentTime - ground.droppedAt()) > time) {
            items.remove(ground);
            ground.decayMe();
        }
    }

    /** @return 0 when the settings leave such an item where it lies */
    private static long usualTime(ItemTemplate template) {
        return template.hasExImmediateEffect()
                ? GeneralConfig.HERB_AUTO_DESTROY_TIME
                : GeneralConfig.AUTODESTROY_ITEM_AFTER * 1000L;
    }

    /** Unless the settings leave the item where it lies. */
    public void add(GroundItem ground) {
        WorldPartition.assertOwner();
        if ((usualTime(ground.item().getTemplate()) > 0)
                && !GeneralConfig.LIST_PROTECTED_ITEMS.contains(ground.getId())) {
            items.add(ground);
        }
    }

    public static ItemsAutoDestroyTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ItemsAutoDestroyTaskManager INSTANCE = new ItemsAutoDestroyTaskManager();
    }
}
