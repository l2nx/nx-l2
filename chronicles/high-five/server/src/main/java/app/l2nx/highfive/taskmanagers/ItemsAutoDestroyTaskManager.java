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
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class ItemsAutoDestroyTaskManager implements Runnable {
    /** @param own of the item itself, 0 for that of the settings, which may be reloaded while it lies there */
    private record Lifetime(boolean herb, int own) {
        /** @return 0 when the settings leave such an item where it lies */
        long millis() {
            final long usual =
                    herb ? GeneralConfig.HERB_AUTO_DESTROY_TIME : GeneralConfig.AUTODESTROY_ITEM_AFTER * 1000L;
            return (usual > 0) && (own > 0) ? own : usual;
        }
    }

    /** Of those with one lifetime the first has lain longest. */
    private final Map<Lifetime, ObjectLinkedOpenHashSet<GroundItem>> items = new LinkedHashMap<>();

    protected ItemsAutoDestroyTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 5000, 5000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        final long now = ClockBridge.wallMillis();
        items.forEach((lifetime, lying) -> {
            final long millis = lifetime.millis();
            if (millis <= 0) {
                lying.clear();
            }
            while (!lying.isEmpty() && ((now - lying.first().droppedAt()) > millis)) {
                final GroundItem ground = lying.removeFirst();
                if (ground.droppedAt() != 0) {
                    MassWork.run(MassWork.Kind.LOOT, ground::decayMe);
                }
            }
        });
    }

    /** Just laid down. Stays where it lies when the settings say so. */
    public void add(GroundItem ground) {
        WorldPartition.assertOwner();
        final ItemTemplate template = ground.item().getTemplate();
        final Lifetime lifetime = new Lifetime(template.hasExImmediateEffect(), template.getAutoDestroyTime());
        if ((lifetime.millis() > 0) && !GeneralConfig.LIST_PROTECTED_ITEMS.contains(ground.getId())) {
            items.computeIfAbsent(lifetime, _ -> new ObjectLinkedOpenHashSet<>())
                    .add(ground);
        }
    }

    /** It lies there no more. */
    public void remove(GroundItem ground) {
        WorldPartition.assertOwner();
        items.values().forEach(lying -> lying.remove(ground));
    }

    public static ItemsAutoDestroyTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ItemsAutoDestroyTaskManager INSTANCE = new ItemsAutoDestroyTaskManager();
    }
}
