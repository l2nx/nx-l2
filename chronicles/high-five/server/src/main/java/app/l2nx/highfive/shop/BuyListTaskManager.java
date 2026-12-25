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
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class BuyListTaskManager {
    private final Object2LongLinkedOpenHashMap<Product> products = new Object2LongLinkedOpenHashMap<>();
    private final ObjectLinkedOpenHashSet<Product> pendingUpdates = new ObjectLinkedOpenHashSet<>();

    protected BuyListTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(new BuyListProductTask(), 1000, 60000, TimeUnit.MILLISECONDS);
        WorldPartition.loop().scheduleAtFixedRate(new BuyListSaveTask(), 50, 50, TimeUnit.MILLISECONDS);
    }

    @SingleWriter
    protected class BuyListProductTask implements Runnable {
        @Override
        public void run() {
            WorldPartition.assertOwner();
            final long currentTime = ClockBridge.wallMillis();
            // Only queues the product, nothing that could change the map, so the walk removes through its iterator.
            for (ObjectIterator<Object2LongMap.Entry<Product>> iterator =
                            products.object2LongEntrySet().fastIterator();
                    iterator.hasNext(); ) {
                final Object2LongMap.Entry<Product> entry = iterator.next();
                if (currentTime > entry.getLongValue()) {
                    pendingUpdates.add(entry.getKey());
                    iterator.remove();
                }
            }
        }
    }

    @SingleWriter
    protected class BuyListSaveTask implements Runnable {
        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (!pendingUpdates.isEmpty()) {
                pendingUpdates.removeFirst().restock();
            }
        }
    }

    public void add(Product product, long endTime) {
        WorldPartition.assertOwner();
        products.putIfAbsent(product, endTime);
    }

    public void update(Product product, long endTime) {
        WorldPartition.assertOwner();
        products.put(product, endTime);
    }

    public void clear() {
        WorldPartition.assertOwner();
        products.clear();
        pendingUpdates.clear();
    }

    public long getRestockDelay(Product product) {
        WorldPartition.assertOwner();
        return products.getLong(product);
    }

    public static BuyListTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final BuyListTaskManager INSTANCE = new BuyListTaskManager();
    }
}
