/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class ItemLifeTimeTaskManager implements Runnable {
    // By the object: a later one may have the handle of an earlier one.
    private final Reference2LongLinkedOpenHashMap<Item> items = new Reference2LongLinkedOpenHashMap<>();

    protected ItemLifeTimeTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 1000, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (items.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.wallMillis();
        try (ScratchBuffers.Snapshot<Item> toCheck = ScratchBuffers.snapshot(items.keySet())) {
            for (Item item : toCheck) {
                if (currentTime > items.getOrDefault(item, Long.MAX_VALUE)) {
                    // First, so that one that fails does not hold up the others for ever.
                    final long endTime = items.removeLong(item);
                    if (!item.endOfLife()) {
                        items.put(item, endTime);
                    }
                }
            }
        }
    }

    public void add(Item item, long endTime) {
        WorldPartition.assertOwner();
        items.putIfAbsent(item, endTime);
    }

    public void remove(Item item) {
        WorldPartition.assertOwner();
        items.removeLong(item);
    }

    public static ItemLifeTimeTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ItemLifeTimeTaskManager INSTANCE = new ItemLifeTimeTaskManager();
    }
}
