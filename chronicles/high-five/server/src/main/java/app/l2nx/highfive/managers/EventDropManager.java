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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.EventDropHolder;
import app.l2nx.highfive.loot.Loot;
import app.l2nx.highfive.loot.LootSettings;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * @author Mobius
 */
@SingleWriter
public class EventDropManager {
    // In the order the events started.
    private final Map<LongTimeEvent, List<EventDropHolder>> eventDrops = new LinkedHashMap<>();

    public void addDrops(LongTimeEvent longTimeEvent, List<EventDropHolder> dropList) {
        WorldPartition.assertOwner();
        eventDrops.put(longTimeEvent, dropList);
    }

    public void removeDrops(LongTimeEvent longTimeEvent) {
        WorldPartition.assertOwner();
        eventDrops.remove(longTimeEvent);
    }

    public void doEventDrop(Creature attacker, Attackable attackable) {
        WorldPartition.assertOwner();
        if (eventDrops.isEmpty()) {
            return;
        }

        if ((attacker == null) || !attacker.isPlayable() || attackable.isFakePlayer()) {
            return;
        }

        final Player player = attacker.controller();
        if ((player.getLevel() - attackable.getLevel())
                > GameSettings.RATES.get().drop().eventLevelGap()) {
            return;
        }

        // A drop runs item and loot code, which may end an event: an event ended meanwhile drops nothing more.
        try (Snapshot<LongTimeEvent> events = ScratchBuffers.snapshot(eventDrops.keySet())) {
            for (LongTimeEvent event : events) {
                final List<EventDropHolder> drops = eventDrops.get(event);
                if (drops != null) {
                    drop(player, attackable, drops);
                }
            }
        }
    }

    private static void drop(Player player, Attackable attackable, List<EventDropHolder> drops) {
        for (EventDropHolder drop : drops) {
            if (!drop.getMonsterIds().isEmpty() && !drop.getMonsterIds().contains(attackable.getId())) {
                continue;
            }

            final int monsterLevel = attackable.getLevel();
            final RandomGenerator random = ClockBridge.random();
            if ((monsterLevel >= drop.getMinLevel())
                    && (monsterLevel <= drop.getMaxLevel())
                    && (random.nextDouble(100) < drop.getChance())) {
                final int itemId = drop.getItemId();
                final long itemCount = drop.getMin() < drop.getMax()
                        ? random.nextLong(drop.getMin(), drop.getMax() + 1)
                        : drop.getMin();
                final LootSettings.Auto auto = GameSettings.LOOT.get().auto();
                if (auto.items().contains(itemId) || auto.monsters() || attackable.isFlying()) {
                    Loot.autoLoot(player, itemId, itemCount, attackable);
                } else {
                    attackable.dropItem(player, itemId, itemCount);
                }
            }
        }
    }

    public static EventDropManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final EventDropManager INSTANCE = new EventDropManager();
    }
}
