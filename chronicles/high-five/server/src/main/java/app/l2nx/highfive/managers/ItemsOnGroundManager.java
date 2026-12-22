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
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.GroundItemRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.GroundItem;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author Enforcer
 */
@Slf4j
@Component
@SingleWriter
public class ItemsOnGroundManager {
    private static final long PROTECTED = -1;
    private static final UUID AGGREGATE_ID = AggregateIds.named(GroundItemsAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ItemsOnGroundManager instance;

    private final ObjectLinkedOpenHashSet<Item> items = new ObjectLinkedOpenHashSet<>();

    private final GroundItemRepository groundItemRepository;
    private final ItemRepository itemRepository;
    private final JdbcAggregateOperations template;

    public ItemsOnGroundManager(
            GroundItemRepository groundItemRepository,
            ItemRepository itemRepository,
            JdbcAggregateOperations template) {
        this.groundItemRepository = groundItemRepository;
        this.itemRepository = itemRepository;
        this.template = template;
        instance = this;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        // Stale rows would reappear if saving is re-enabled later.
        if (!GeneralConfig.SAVE_DROPPED_ITEM && GeneralConfig.CLEAR_DROPPED_ITEM_TABLE) {
            emptyTable();
        }

        // Also with saving off: left behind, such a row would put the item on the ground at a later start.
        final int heldElsewhere = itemRepository.deleteFromGroundHeldElsewhere();
        if (heldElsewhere > 0) {
            log.warn("Forgot {} ground items that are somewhere else already.", heldElsewhere);
        }
        itemRepository.deleteVoid();
        if (!GeneralConfig.SAVE_DROPPED_ITEM) {
            return;
        }

        final Map<UUID, ItemEntity> itemRows = itemRepository.findSavedOnGround();
        final List<GroundItem> stored = groundItemRepository.findAll();
        int count = 0;
        for (GroundItem row : stored) {
            final ItemTemplate itemTemplate = ItemData.getInstance().getTemplate(row.itemTemplateId());
            if (itemTemplate == null) {
                log.warn("Skipped ground item {} of unknown template {}.", row.id(), row.itemTemplateId());
                continue;
            }

            final ItemEntity itemRow = itemRows.get(row.id());
            final long dropTime = unprotected(row, itemTemplate)
                    ? ClockBridge.wallMillis()
                    : row.protectedItem() ? PROTECTED : epochMillisOrZero(row.droppedAt());
            final int handle = IdManager.getInstance().handleOf(row.id());
            final Item item;
            if (itemRow == null) {
                // Never saved with a holder, or the save of its last holder deleted the row (#381).
                item = new Item(handle, itemTemplate);
                if (item.isStackable()) {
                    item.setCount(row.count());
                }
                item.setEnchantLevel(row.enchantLevel());
            } else {
                // Its own row was saved together with whoever dropped it, the ground row with nobody: after a crash
                // the count and the enchant level of the item are those its last holder paid for.
                item = Item.restoreStored(0, handle, itemRow);
            }
            World.addObject(item);

            item.setXYZ(row.x(), row.y(), row.z());
            item.setWorldRegion(World.getRegion(item));
            item.getWorldRegion().addVisibleObject(item);
            item.setDropTime(dropTime);
            item.setProtected(dropTime == PROTECTED);
            item.setSpawned(true);
            World.addVisibleObject(item, item.getWorldRegion());
            items.add(item);
            count++;

            if (!GeneralConfig.LIST_PROTECTED_ITEMS.contains(item.getId())
                    && (dropTime > PROTECTED)
                    && (((GeneralConfig.AUTODESTROY_ITEM_AFTER > 0) && !itemTemplate.hasExImmediateEffect())
                            || ((GeneralConfig.HERB_AUTO_DESTROY_TIME > 0) && itemTemplate.hasExImmediateEffect()))) {
                ItemsAutoDestroyTaskManager.getInstance().addItem(item);
            }
        }

        log.info("Loaded {} items.", count);

        final boolean emptied = GeneralConfig.EMPTY_DROPPED_ITEM_TABLE_AFTER_LOAD;
        if (emptied) {
            emptyTable();
        }
        WorldPartition.writeBehind()
                .register(new GroundItemsAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "ground_items",
                                emptied ? List.of() : stored,
                                this::groundRows,
                                GroundItem::id,
                                new TemplatePartWriter<>(template),
                                groundItemRepository::findAll))));
    }

    /** Cursed weapons are kept by their own aggregate. */
    public List<GroundItem> groundRows() {
        WorldPartition.assertOwner();
        final List<GroundItem> rows = new ArrayList<>();
        for (Item item : items) {
            if (CursedWeaponsManager.getInstance().isCursed(item.getId())) {
                continue;
            }

            IdManager.getInstance()
                    .findId(item.getObjectId())
                    .ifPresent(id -> rows.add(GroundItem.builder()
                            .id(id)
                            .itemTemplateId(item.getId())
                            .count(item.getCount())
                            .enchantLevel(item.getEnchantLevel())
                            .x(item.getX())
                            .y(item.getY())
                            .z(item.getZ())
                            .droppedAt(item.isProtected() ? null : instantOrNull(item.getDropTime()))
                            .protectedItem(item.isProtected())
                            .build()));
        }
        return rows;
    }

    /**
     * If DestroyPlayerDroppedItem was previously false, items currently protected are added to ItemsAutoDestroy; the
     * next save stores them unprotected.
     */
    private static boolean unprotected(GroundItem row, ItemTemplate template) {
        return GeneralConfig.DESTROY_DROPPED_PLAYER_ITEM
                && row.protectedItem()
                && (GeneralConfig.DESTROY_EQUIPABLE_PLAYER_ITEM || !template.isEquipable());
    }

    public void save(Item item) {
        WorldPartition.assertOwner();
        if (!GeneralConfig.SAVE_DROPPED_ITEM) {
            return;
        }

        items.add(item);
    }

    public void removeObject(Item item) {
        WorldPartition.assertOwner();
        if (GeneralConfig.SAVE_DROPPED_ITEM) {
            items.remove(item);
        }
    }

    /** Runs in the startup pass only, before the aggregate holds any row. */
    @StartupPass
    private void emptyTable() {
        groundItemRepository.deleteAll();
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
