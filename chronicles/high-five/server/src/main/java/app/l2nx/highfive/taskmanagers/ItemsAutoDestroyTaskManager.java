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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.loot.LootSettings;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class ItemsAutoDestroyTaskManager implements Runnable {
    private enum Of {
        HERB,
        MONSTER,
        PLAYER
    }

    /** @param own of the item itself, 0 for that of the settings, which may be reloaded while it lies there */
    private record Lifetime(Of of, int own) {
        /** @return 0 when the settings leave such an item where it lies */
        long millis() {
            final LootSettings.Ground settings = GameSettings.LOOT.get().ground();
            final Duration usual = switch (of) {
                case HERB -> settings.herbLifetime();
                case MONSTER -> settings.lifetime();
                case PLAYER -> settings.laidDownLifetime();
            };
            return usual.isPositive() && (own > 0) ? own : usual.toMillis();
        }

        /** Whether there is a row to delete: a player's things have one, those of monsters by the settings. */
        boolean isInTheDatabase() {
            return (of == Of.PLAYER)
                    || ((of == Of.MONSTER) && GameSettings.LOOT.get().ground().monsterLootSaved());
        }
    }

    private static final long PERIOD_MILLIS = 5_000;
    // What was laid down together runs out together, so it is handed over in portions.
    private static final int AT_A_TIME = 200;
    /** So many are one piece of work and one transaction: with one for each the writes fell behind by hundreds of thousands. */
    private static final int IN_ONE_MOVE = 20;

    private static final long NEXT_PORTION_MILLIS = 50;

    /**
     * Of those with one lifetime the first has lain longest. A set that never shrinks: one that does moves all it holds while
     * the world waits.
     */
    private final Map<Lifetime, LinkedHashSet<GroundItem>> items = new LinkedHashMap<>();

    protected ItemsAutoDestroyTaskManager() {
        WorldPartition.loop().schedule(this, PERIOD_MILLIS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        // The last saves wait for every move, and the start deletes what has run out.
        if (WorldPartition.writeBehind().isLastSaves()) {
            return;
        }

        final long pause = destroy(AT_A_TIME) ? NEXT_PORTION_MILLIS : PERIOD_MILLIS;
        // After the portion, which may wait for a crowd: the next ones would pile up behind it, and the loot of a boss
        // behind them.
        MassWork.run(MassWork.Kind.LOOT, () -> WorldPartition.loop().schedule(this, pause, TimeUnit.MILLISECONDS));
    }

    /** @return whether something may be left that has lain long enough */
    private boolean destroy(int most) {
        final long now = ClockBridge.wallMillis();
        final boolean isDatabaseBehind = WorldPartition.writeBehind().isBehind();
        final List<GroundItem> over = new ArrayList<>();
        for (Map.Entry<Lifetime, LinkedHashSet<GroundItem>> of : items.entrySet()) {
            if (isDatabaseBehind && of.getKey().isInTheDatabase()) {
                continue;
            }
            final long millis = of.getKey().millis();
            final LinkedHashSet<GroundItem> lying = of.getValue();
            if (millis <= 0) {
                lying.clear();
            }
            while ((over.size() < most)
                    && !lying.isEmpty()
                    && ((now - lying.getFirst().droppedAt()) > millis)) {
                final GroundItem ground = lying.removeFirst();
                if (ground.droppedAt() != 0) {
                    over.add(ground);
                }
            }
        }
        for (int from = 0; from < over.size(); from += IN_ONE_MOVE) {
            final List<GroundItem> together = over.subList(from, Math.min(from + IN_ONE_MOVE, over.size()));
            MassWork.run(MassWork.Kind.LOOT, () -> vanish(together));
        }
        return isDatabaseBehind || (over.size() == most);
    }

    private static void vanish(List<GroundItem> together) {
        final List<GroundItem> unheld = new ArrayList<>();
        for (GroundItem ground : together) {
            if (ground.item().getHolder() == null) {
                unheld.add(ground);
            } else {
                // Its row goes with the save of its character, which has nothing to do with the others.
                ground.decayMe();
            }
        }
        WorldPartition.writeBehind().move(() -> unheld.forEach(GroundItem::decayMe));
    }

    /** Just laid down. Stays where it lies when the settings say so. */
    public void add(GroundItem ground) {
        WorldPartition.assertOwner();
        final ItemTemplate template = ground.item().getTemplate();
        final Lifetime lifetime = new Lifetime(kindOf(ground, template), template.getAutoDestroyTime());
        if ((lifetime.millis() > 0)
                && !GameSettings.LOOT.get().ground().lastingItems().contains(ground.getId())) {
            items.computeIfAbsent(lifetime, _ -> new LinkedHashSet<>()).add(ground);
        }
    }

    private static Of kindOf(GroundItem ground, ItemTemplate template) {
        if (template.hasExImmediateEffect()) {
            return Of.HERB;
        }
        return ground.isLaidDownByAPlayer() ? Of.PLAYER : Of.MONSTER;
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
