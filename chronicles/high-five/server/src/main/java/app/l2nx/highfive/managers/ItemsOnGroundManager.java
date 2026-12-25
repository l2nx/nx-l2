/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.loot.LootSettings;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The items a restart brings back to the ground. Where one lies is a part of its own row: an item dropped by a loaded
 * character is saved with it, any other alone, and only once it has lain for {@link #SAVED_AFTER_MILLIS}, as most of
 * what monsters drop is picked up sooner.
 *
 * @author Enforcer
 */
@Slf4j
@Component
@SingleWriter
public class ItemsOnGroundManager {
    static final long SAVED_AFTER_MILLIS = 30_000;
    private static final long CHECK_MILLIS = 5_000;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ItemsOnGroundManager instance;

    // Without a holder and not written yet, with the game time of the drop, the oldest first.
    private final Object2LongLinkedOpenHashMap<GroundItem> fresh = new Object2LongLinkedOpenHashMap<>();

    private final ItemRepository itemRepository;

    public ItemsOnGroundManager(ItemRepository itemRepository) {
        this.itemRepository = itemRepository;
        instance = this;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        WorldPartition.loop().scheduleAtFixedRate(this::saveLain, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS);
        itemRepository.deleteVoidWithoutPlace();
        final LootSettings.Ground settings = GameSettings.LOOT.get().ground();
        if (!settings.monsterLootSaved()) {
            itemRepository.deleteLeftByMonsters();
        }
        final Instant now = ClockBridge.wallClock().instant();
        if (settings.laidDownLifetime().isPositive()) {
            itemRepository.deleteLaidDownBefore(now.minus(settings.laidDownLifetime()), settings.lastingItems());
        }

        final List<GroundItem> lying = new ArrayList<>();
        itemRepository.readOnGround(rows -> rows.forEach(row -> {
            final Item item = Item.restoreStored(0, row);
            if (item != null) {
                lying.add(GroundItem.restore(item, withItsTime(row.ground(), now)));
            }
        }));
        // They run out in the order they are added in.
        lying.sort(Comparator.comparingLong(GroundItem::droppedAt));
        lying.forEach(ItemsAutoDestroyTaskManager.getInstance()::add);

        log.info("Loaded {} items.", lying.size());
    }

    /** That of a monster's thing begins anew at each start. */
    private static GroundPlace withItsTime(GroundPlace place, Instant now) {
        return place.droppedBy() == null ? place.toBuilder().droppedAt(now).build() : place;
    }

    /** An item no loaded character holds came to lie on the ground. */
    public void dropped(GroundItem ground) {
        WorldPartition.assertOwner();
        fresh.put(ground, WorldPartition.loop().gameNow());
    }

    /** It was picked up or destroyed. */
    public void left(GroundItem ground) {
        WorldPartition.assertOwner();
        fresh.removeLong(ground);
    }

    private void saveLain() {
        saveDroppedBefore(WorldPartition.loop().gameNow() - SAVED_AFTER_MILLIS);
    }

    /** Before the last save of a stopping server, which so keeps the freshest drops too. */
    public void saveAll() {
        WorldPartition.assertOwner();
        saveDroppedBefore(WorldPartition.loop().gameNow());
    }

    // One move, so one transaction for all of them.
    private void saveDroppedBefore(long gameMillis) {
        WorldPartition.writeBehind().move(() -> {
            while (!fresh.isEmpty() && (fresh.getLong(fresh.firstKey()) <= gameMillis)) {
                final GroundItem ground = fresh.firstKey();
                fresh.removeFirstLong();
                ground.item().saveUnheld();
            }
        });
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static ItemsOnGroundManager getInstance() {
        WorldPartition.assertOwner();
        final ItemsOnGroundManager current = instance;
        if (current == null) {
            throw new IllegalStateException("ItemsOnGroundManager is used before the Spring context created it.");
        }
        return current;
    }
}
