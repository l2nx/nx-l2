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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.repository.References;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.util.GMAudit;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Manages the creation and destruction of items within the game.
 * @author Mobius
 */
@Slf4j
@Component
@SingleWriter
public class ItemManager {
    /** Few, as one that is worn costs its owner new stats; more follow while the share of the pass lasts. */
    private static final int DESTROYED_AT_ONCE = 10;

    private static final Logger ITEM_LOG = LoggerFactory.getLogger("item");

    private static ItemManager instance;

    private final ItemRepository itemRepository;
    private final IdentityRegistry registry;
    private final WorldMail worldMail;
    private final BackgroundQueries queries;

    public ItemManager(
            ItemRepository itemRepository, IdentityRegistry registry, WorldMail worldMail, BackgroundQueries queries) {
        this.itemRepository = itemRepository;
        this.registry = registry;
        this.worldMail = worldMail;
        this.queries = queries;
        instance = this;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static ItemManager getInstance() {
        WorldPartition.assertOwner();
        final ItemManager current = instance;
        if (current == null) {
            throw new IllegalStateException("ItemManager is used before the Spring context created it.");
        }
        return current;
    }

    public static Item createItem(ItemProcessType process, int itemId, long count, Creature actor, Object reference) {
        WorldPartition.assertOwner();
        final Item item = new Item(IdManager.getInstance().getNextId(), itemId);
        LiveItems.add(item);

        if (item.isStackable() && (count > 1)) {
            item.setCount(count);
        }

        if ((GeneralConfig.LOG_ITEMS && ((!GeneralConfig.LOG_ITEMS_SMALL_LOG) && (!GeneralConfig.LOG_ITEMS_IDS_ONLY)))
                || (GeneralConfig.LOG_ITEMS_SMALL_LOG && (item.isEquipable() || (item.getId() == Inventory.ADENA_ID)))
                || (GeneralConfig.LOG_ITEMS_IDS_ONLY && GeneralConfig.LOG_ITEMS_IDS_LIST.contains(item.getId()))) {
            if (item.isEnchanted()) {
                ITEM_LOG.info(
                        "CREATE:{}, item {}:+{} {}({}), {}, {}",
                        process,
                        item.getObjectId(),
                        item.getEnchantLevel(),
                        item.getTemplate().getName(),
                        item.getCount(),
                        actor,
                        reference);
            } else {
                ITEM_LOG.info(
                        "CREATE:{}, item {}:{}({}), {}, {}",
                        process,
                        item.getObjectId(),
                        item.getTemplate().getName(),
                        item.getCount(),
                        actor,
                        reference);
            }
        }

        if ((actor != null) && actor.isGM() && GeneralConfig.GMAUDIT) {
            GMAudit.logItemAction(
                    actor,
                    process + "(id: " + itemId + " count: " + count + " name: " + item.getName() + " objId: "
                            + item.getObjectId() + ")",
                    reference);
        }

        return item;
    }

    public static void destroyItem(ItemProcessType process, Item item, Player actor, Object reference) {
        WorldPartition.assertOwner();
        final long old = item.getCount();
        // Marked while the handle still resolves to the item's id: the holder's next save deletes the row.
        final ItemHolding holder = item.getHolder();
        if (holder != null) {
            holder.destroyed(item);
        }
        item.setCount(0);
        item.setOwnerId(0);
        item.setItemLocation(ItemLocation.VOID);

        LiveItems.remove(item);
        item.saveUnheld();
        IdManager.getInstance().releaseId(item.getObjectId());
        logDestroyed(process, item, old, actor, reference);
    }

    private static void logDestroyed(ItemProcessType process, Item item, long old, Player actor, Object reference) {
        if ((process != null) && (process != ItemProcessType.NONE)) {
            if ((GeneralConfig.LOG_ITEMS
                            && ((!GeneralConfig.LOG_ITEMS_SMALL_LOG) && (!GeneralConfig.LOG_ITEMS_IDS_ONLY)))
                    || (GeneralConfig.LOG_ITEMS_SMALL_LOG
                            && (item.isEquipable() || (item.getId() == Inventory.ADENA_ID)))
                    || (GeneralConfig.LOG_ITEMS_IDS_ONLY && GeneralConfig.LOG_ITEMS_IDS_LIST.contains(item.getId()))) {
                if (item.isEnchanted()) {
                    ITEM_LOG.info(
                            "DELETE:{}, item {}:+{} {}(0), PrevCount({}), {}, {}",
                            process,
                            item.getObjectId(),
                            item.getEnchantLevel(),
                            item.getTemplate().getName(),
                            old,
                            actor,
                            reference);
                } else {
                    ITEM_LOG.info(
                            "DELETE:{}, item {}:{}(0), PrevCount({}), {}, {}",
                            process,
                            item.getObjectId(),
                            item.getTemplate().getName(),
                            old,
                            actor,
                            reference);
                }
            }

            if ((actor != null) && actor.isGM() && GeneralConfig.GMAUDIT) {
                GMAudit.logItemAction(
                        actor,
                        process + "(id: " + item.getId() + " count: 0 itemObjId: " + item.getObjectId() + ")",
                        reference);
            }
        }
    }

    /**
     * The items the owner keeps in those locations with their children, read once when the owner loads.
     *
     * @return unslotted first, then by slot
     */
    @StartupPass
    public List<ItemEntity> findStored(int ownerId, List<ItemLocation> locations) {
        WorldPartition.assertOwner();
        return itemRepository.findOwned(References.required(registry, ownerId), locations);
    }

    /**
     * @return the owner of any stored item of the template; an item attached to a mail has none
     */
    @StartupPass
    public Optional<Integer> findAnyOwner(int itemId) {
        WorldPartition.assertOwner();
        return itemRepository.findAnyOwner(itemId);
    }

    /**
     * The row of an item no loaded character holds, for the linked save of the move that touched it. Memory wins after
     * a failed save: the write takes the stored version, which a commit whose answer was lost may have bumped.
     *
     * @return empty for an item destroyed already
     */
    public Optional<UnheldRow> unheldRow(Item item) {
        WorldPartition.assertOwner();
        // A destroyed item's handle has no id left, and its delete may still wait for a write of its last holder.
        final Optional<UUID> itemId = item.keepsNoRow() && !item.hasPersistentId()
                ? registry.findId(item.getObjectId())
                : Optional.of(item.getPersistentId());
        return itemId.map(id -> new UnheldItem(id, item));
    }

    /**
     * In portions, as thousands may hold them. Loaded items go in memory, their holders' saves delete their rows; the
     * rows of the others go in one statement per template off the loop, but those of {@link KeptOwners}. Mail rows go
     * through the mail ledger, once no transaction is in flight any more, so a claim finds them destroyed.
     */
    public void destroyItemsOfTemplates(List<Integer> itemIds) {
        WorldPartition.assertOwner();
        final List<Integer> templates = List.copyOf(itemIds);
        final Queue<Item> due = new ArrayDeque<>();
        templates.forEach(itemId -> due.addAll(LiveItems.of(itemId)));
        destroyNext(due, templates);
    }

    // One portion asks for the next, so that a siege or an instance among the crowd work does not wait for all of them.
    private void destroyNext(Queue<Item> due, List<Integer> templates) {
        MassWork.run(MassWork.Kind.CROWD, () -> {
            for (int i = 0; (i < DESTROYED_AT_ONCE) && !due.isEmpty(); i++) {
                final Item item = due.poll();
                if (LiveItems.find(item.getObjectId()) == item) {
                    destroyQuietly(item);
                }
            }
            if (due.isEmpty()) {
                // With those that were loaded meanwhile.
                MassWork.run(MassWork.Kind.CROWD, () -> finishTemplates(templates));
            } else {
                destroyNext(due, templates);
            }
        });
    }

    private void finishTemplates(List<Integer> templates) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        final KeptOwners kept = KeptOwners.now();
        forEachTemplate(templates, itemId -> destroyItemsOfTemplate(itemId, kept, ScheduledRetry.pauses()));

        final Set<UUID> transacting = inFlight.aggregates();
        if (transacting.isEmpty()) {
            purgeMails(templates);
            return;
        }
        final int[] waiting = {transacting.size()};
        for (UUID aggregateId : transacting) {
            inFlight.whenIdle(aggregateId, () -> {
                waiting[0]--;
                if (waiting[0] == 0) {
                    purgeMails(templates);
                }
            });
        }
    }

    /** An item taken out of a mail just before the purge is in a bag by then. */
    private void purgeMails(List<Integer> templates) {
        worldMail.purgeItemTemplates(templates, () -> templates.forEach(itemId -> destroyLoaded(LiveItems.of(itemId))));
    }

    /**
     * Owners whose rows the statement leaves alone.
     *
     * @param inMemory their own save deletes the rows of what was destroyed: a row that is gone by then would fail it
     * @param unsettled loading, leaving or in a transaction: whether they have the item is known only when that ends
     */
    private record KeptOwners(Set<UUID> inMemory, Set<UUID> unsettled) {
        static KeptOwners now() {
            final Set<UUID> unsettled =
                    new HashSet<>(WorldPartition.loadedCharacters().busy());
            unsettled.addAll(WorldPartition.inFlightAggregates().aggregates());
            return new KeptOwners(
                    WorldPartition.writeBehind().aggregates().stream()
                            .map(Aggregate::id)
                            .collect(Collectors.toSet()),
                    unsettled);
        }

        Set<UUID> all() {
            final Set<UUID> all = new HashSet<>(inMemory);
            all.addAll(unsettled);
            return all;
        }
    }

    private static void forEachTemplate(List<Integer> itemIds, IntConsumer destroy) {
        for (int itemId : itemIds) {
            try {
                destroy.accept(itemId);
            } catch (RuntimeException e) {
                log.warn("Could not destroy the items of template {}: {}", itemId, e.getMessage(), e);
            }
        }
    }

    // A failed delete is tried again on a loop timer, from the start: an owner kept by then may have an item in memory.
    private void destroyItemsOfTemplate(int itemId, KeptOwners kept, BackOffExecution pauses) {
        destroyLoaded(LiveItems.of(itemId));
        final List<Integer> stillLoaded = objectIds(LiveItems.of(itemId));
        queries.run(
                () -> {
                    itemRepository.deleteByItemIdExcept(itemId, stillLoaded, kept.all());
                    return itemId;
                },
                WorldPartition::offer,
                _ -> {
                    // Read before its row was deleted: an event ends while the server starts, and the items on the
                    // ground are loaded after it.
                    destroyLoaded(LiveItems.of(itemId));
                    kept.unsettled()
                            .forEach(owner -> MassWork.run(
                                    MassWork.Kind.CROWD,
                                    () -> WorldPartition.inFlightAggregates()
                                            .whenIdle(owner, () -> destroyItemsOfTemplateOf(owner, itemId))));
                },
                failure -> {
                    final long pause = pauses.nextBackOff();
                    log.warn("Rows of item template {} not deleted, tried again in {} ms", itemId, pause, failure);
                    WorldPartition.loop()
                            .schedule(
                                    () -> destroyItemsOfTemplate(itemId, KeptOwners.now(), pauses),
                                    pause,
                                    TimeUnit.MILLISECONDS);
                });
    }

    /** A world aggregate's items are in memory and went already: only a character's rows are left. */
    private void destroyItemsOfTemplateOf(UUID owner, int itemId) {
        final boolean worldAggregate = WorldPartition.writeBehind()
                .find(owner)
                .filter(aggregate -> !(aggregate instanceof CharacterAggregate))
                .isPresent();
        final OptionalInt handle = registry.findHandle(owner);
        if (worldAggregate || handle.isEmpty()) {
            return;
        }
        PlayerPersistenceManager.getInstance()
                .applyToCharacter(
                        handle.getAsInt(),
                        player -> destroyLoaded(LiveItems.of(itemId).stream()
                                .filter(item -> item.getOwnerId() == player.getObjectId())
                                .toList()),
                        characterId -> itemRepository.deleteOfOwnerByItemIdExcept(itemId, characterId, List.of()));
    }

    /** Destroys the control item of a pet whose master may have left the world. */
    public void destroyControlItemOf(int ownerHandle, UUID itemId) {
        WorldPartition.assertOwner();
        PlayerPersistenceManager.getInstance()
                .applyToCharacter(
                        ownerHandle,
                        player -> {
                            registry.findHandle(itemId).stream()
                                    .mapToObj(player.getInventory()::getItemByObjectId)
                                    .filter(Objects::nonNull)
                                    .forEach(item -> Items.charge(ItemProcessType.DESTROY, player, item, 1, null));
                            PetInventory.giveWithoutControlItem(player);
                        },
                        characterId -> itemRepository.deleteOfOwner(itemId, characterId));
    }

    private static void destroyLoaded(List<Item> items) {
        for (Item item : items) {
            if (!destroyQuietly(item)) {
                log.warn(
                        "Item {} stays loaded in {} of {}: it was not destroyed through a container.",
                        item,
                        item.getItemLocation(),
                        item.getOwnerId());
            }
        }
    }

    private static List<Integer> objectIds(List<Item> items) {
        return items.stream().map(Item::getObjectId).toList();
    }

    private static boolean destroyQuietly(Item item) {
        try {
            return destroyLoaded(item);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Could not destroy the loaded item {}: {}", item, e.getMessage(), e);
            return false;
        }
    }

    private static boolean destroyLoaded(Item item) {
        final int ownerId = item.getOwnerId();
        final long count = item.getCount();
        return switch (item.getItemLocation()) {
            case INVENTORY, PAPERDOLL -> {
                final Player player = World.getPlayer(ownerId);
                yield (player != null) && Items.charge(ItemProcessType.DESTROY, player, item, count, null);
            }
            case PET, PET_EQUIP -> {
                final Pet pet = World.getPet(ownerId);
                if (pet != null) {
                    yield pet.useUp(ItemProcessType.DESTROY, item, count);
                }
                final Player master = World.getPlayer(ownerId);
                yield (master != null) && KeptPetItems.destroy(master, ItemProcessType.DESTROY, item);
            }
            case VOID -> {
                if (!(World.findObject(item.getObjectId()) instanceof GroundItem ground) || !ground.decayMe()) {
                    yield false;
                }
                logDestroyed(ItemProcessType.DESTROY, item, count, null, null);
                yield true;
            }
            default -> {
                final ItemContainer container = storageOf(item);
                yield (container != null)
                        && ItemTransfers.take(ItemProcessType.DESTROY, container, item, count, null, null);
            }
        };
    }

    private static ItemContainer storageOf(Item item) {
        return switch (item.getItemLocation()) {
            case WAREHOUSE -> ofPlayer(item, Player::getWarehouse);
            case FREIGHT -> ofPlayer(item, Player::getFreight);
            case REFUND -> ofPlayer(item, Player::getRefund);
            case CLANWH -> {
                final Clan clan = ClanTable.getInstance().getClan(item.getOwnerId());
                yield clan == null ? null : clan.getWarehouse();
            }
            default -> null;
        };
    }

    private static ItemContainer ofPlayer(Item item, Function<Player, ItemContainer> container) {
        final Player player = World.getPlayer(item.getOwnerId());
        return player == null ? null : container.apply(player);
    }

    /** Equal by the item's id: a group linking the row twice, as two moves into one stack do, writes it once. */
    @EqualsAndHashCode(onlyExplicitlyIncluded = true)
    private final class UnheldItem implements UnheldRow {
        @EqualsAndHashCode.Include
        private final UUID itemId;

        private final Item item;

        private UnheldItem(UUID itemId, Item item) {
            this.itemId = itemId;
            this.item = item;
        }

        @Override
        public UUID id() {
            return itemId;
        }

        @Override
        public Write freeze(boolean reconcile) {
            final boolean mayHaveRow = reconcile && !item.hasRow();
            // Its holder saw no row to delete: the version was still 0.
            final boolean goneWithItsHolder =
                    mayHaveRow && ((item.getCount() == 0) || (item.getItemLocation() == ItemLocation.REFUND));
            if (item.isPending() || ((item.getHolder() != null) && !goneWithItsHolder)) {
                return mayHaveRow ? findRow() : null;
            }
            if (item.keepsNoRow()) {
                if (!item.hasRow() && !mayHaveRow) {
                    return null;
                }
                final ItemEntity row = ItemEntity.builder()
                        .id(itemId)
                        .version(item.getVersion())
                        .build();
                return () -> {
                    (reconcile ? itemRepository.findVersion(itemId) : Optional.of(row.version()))
                            .ifPresent(version -> itemRepository.delete(
                                    row.toBuilder().version(version).build()));
                    return () -> item.setVersion(0);
                };
            }
            final ItemEntity row = item.toEntity(
                    itemId, item.isKeptOnGround() ? null : References.required(registry, item.getOwnerId()));
            return new Refusable<>(
                    row,
                    candidate -> {
                        final ItemEntity written = itemRepository.save(
                                reconcile || (candidate != row)
                                        ? candidate.toBuilder()
                                                .version(itemRepository
                                                        .findVersion(itemId)
                                                        .orElse(0L))
                                                .build()
                                        : row);
                        return () -> item.setVersion(written.version());
                    },
                    () -> row.bases(itemRepository.find(itemId).orElse(null)),
                    () -> {});
        }

        /** Takes only the stored version, so the item's own save updates or deletes the row instead of missing it. */
        private Write findRow() {
            return () -> {
                final Optional<Long> stored = itemRepository.findVersion(itemId);
                return () -> stored.filter(_ -> !item.hasRow()).ifPresent(item::setVersion);
            };
        }
    }
}
