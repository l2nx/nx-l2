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
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class ItemsAutoDestroyTaskManager implements Runnable {
    private final ObjectLinkedOpenHashSet<Item> items = new ObjectLinkedOpenHashSet<>();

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
        try (ScratchBuffers.Snapshot<Item> dropped = ScratchBuffers.snapshot(items)) {
            for (Item itemInstance : dropped) {
                if (items.contains(itemInstance)) {
                    destroyIfExpired(itemInstance, currentTime);
                }
            }
        }
    }

    private void destroyIfExpired(Item itemInstance, long currentTime) {
        if ((itemInstance.getDropTime() == 0) || (itemInstance.getItemLocation() != ItemLocation.VOID)) {
            items.remove(itemInstance);
            return;
        }

        final long autoDestroyTime;
        if (itemInstance.getTemplate().getAutoDestroyTime() > 0) {
            autoDestroyTime = itemInstance.getTemplate().getAutoDestroyTime();
        } else if (itemInstance.getTemplate().hasExImmediateEffect()) {
            autoDestroyTime = GeneralConfig.HERB_AUTO_DESTROY_TIME;
        } else {
            autoDestroyTime = ((GeneralConfig.AUTODESTROY_ITEM_AFTER == 0)
                    ? 3600000
                    : GeneralConfig.AUTODESTROY_ITEM_AFTER * 1000);
        }

        if ((currentTime - itemInstance.getDropTime()) > autoDestroyTime) {
            items.remove(itemInstance);
            itemInstance.decayMe();
            if (GeneralConfig.SAVE_DROPPED_ITEM) {
                ItemsOnGroundManager.getInstance().removeObject(itemInstance);
            }
        }
    }

    public void addItem(Item item) {
        WorldPartition.assertOwner();
        item.setDropTime(ClockBridge.wallMillis());
        items.add(item);
    }

    public static ItemsAutoDestroyTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ItemsAutoDestroyTaskManager INSTANCE = new ItemsAutoDestroyTaskManager();
    }
}
