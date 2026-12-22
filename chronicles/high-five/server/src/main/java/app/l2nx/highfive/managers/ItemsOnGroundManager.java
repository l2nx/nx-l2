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

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.GroundItem;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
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
    /** The drop time of an item that auto-destroy leaves alone. */
    private static final long EXEMPT = -1;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ItemsOnGroundManager instance;

    // Without a holder and not written yet, with the game time of the drop, the oldest first.
    private final Object2LongLinkedOpenHashMap<Item> fresh = new Object2LongLinkedOpenHashMap<>();

    private final ItemRepository itemRepository;

    public ItemsOnGroundManager(ItemRepository itemRepository) {
        this.itemRepository = itemRepository;
        instance = this;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        WorldPartition.loop().scheduleAtFixedRate(this::saveLain, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS);
        if (!GeneralConfig.SAVE_DROPPED_ITEM) {
            itemRepository.deleteVoid();
            return;
        }

        itemRepository.deleteVoidWithoutPlace();
        int count = 0;
        for (ItemEntity row : itemRepository.findOnGround()) {
            final Item item = Item.restoreStored(0, IdManager.getInstance().handleOf(row.id()), row);
            if (item == null) {
                continue;
            }

            World.addObject(item);
            final GroundItem place = unprotected(row.ground(), item.getTemplate());
            final long dropTime = place.protectedItem() ? EXEMPT : epochMillisOrZero(place.droppedAt());
            item.restoreOnGround(place, dropTime);
            count++;

            if (!GeneralConfig.LIST_PROTECTED_ITEMS.contains(item.getId())
                    && (dropTime > EXEMPT)
                    && (GeneralConfig.AUTODESTROY_ITEM_AFTER > 0)) {
                ItemsAutoDestroyTaskManager.getInstance().addItem(item);
            }
        }

        log.info("Loaded {} items.", count);
    }

    /** Player drops saved while DestroyPlayerDroppedItem was off fall to auto-destroy once it is on. */
    private static GroundItem unprotected(GroundItem place, ItemTemplate template) {
        final boolean destroyed = GeneralConfig.DESTROY_DROPPED_PLAYER_ITEM
                && place.protectedItem()
                && (GeneralConfig.DESTROY_EQUIPABLE_PLAYER_ITEM || !template.isEquipable());
        return destroyed
                ? place.toBuilder()
                        .protectedItem(false)
                        .droppedAt(ClockBridge.wallClock().instant())
                        .build()
                : place;
    }

    /** An item no loaded character holds came to lie on the ground. */
    public void dropped(Item item) {
        WorldPartition.assertOwner();
        fresh.put(item, WorldPartition.loop().gameNow());
    }

    /** It was picked up or destroyed. */
    public void left(Item item) {
        WorldPartition.assertOwner();
        fresh.removeLong(item);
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
                final Item item = fresh.firstKey();
                fresh.removeFirstLong();
                item.saveUnheld();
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
