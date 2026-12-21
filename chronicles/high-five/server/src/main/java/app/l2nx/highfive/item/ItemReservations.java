/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.item.repository.UnstoredItem;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A reservation marks its items pending; after the commit memory applies each row's change without writing the
 * database, so a stack that took in more meanwhile keeps it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ItemReservations {
    private final IdentityRegistry registry;

    /** The row of a held item as the transaction writes it; an item created since the last save carries its row. */
    public ItemRowState row(UUID ownerId, Item item) {
        final UUID itemId = registry.idOf(item.getObjectId());
        return ItemRowState.builder()
                .itemHandle(item.getObjectId())
                .itemId(itemId)
                .ownerId(ownerId)
                .itemTemplateId(item.getId())
                .count(item.getCount())
                .unstoredRow(item.hasRow() ? null : unstoredRow(itemId, ownerId, item))
                .build();
    }

    /** @return {@code null} when one of the stacks is already pending */
    public IncomingTargets reserveIncoming(
            int characterHandle,
            UUID characterId,
            List<ItemRowState> stacks,
            ItemRowState adena,
            IntSet newStackTemplates) {
        final IntSet handles = new IntOpenHashSet();
        stacks.forEach(stack -> handles.add(stack.itemHandle()));
        if (adena != null) {
            handles.add(adena.itemHandle());
        }
        if (!WorldPartition.pendingItems().reserve(handles)) {
            return null;
        }
        WorldPartition.awaitedStacks().await(characterHandle, newStackTemplates);
        return IncomingTargets.builder()
                .characterHandle(characterHandle)
                .characterId(characterId)
                .stacks(stacks)
                .adena(adena)
                .newStackTemplates(List.copyOf(newStackTemplates))
                .build();
    }

    public void release(IncomingTargets targets) {
        final IntSet handles = new IntOpenHashSet();
        targets.stacks().forEach(stack -> handles.add(stack.itemHandle()));
        if (targets.adena() != null) {
            handles.add(targets.adena().itemHandle());
        }
        WorldPartition.pendingItems().release(handles);
        WorldPartition.awaitedStacks()
                .release(targets.characterHandle(), new IntArrayList(targets.newStackTemplates()));
    }

    public void release(List<ReservedItem> leaving) {
        final IntSet handles = new IntOpenHashSet();
        leaving.forEach(item -> handles.add(item.row().itemHandle()));
        WorldPartition.pendingItems().release(handles);
    }

    public void applyLeaving(
            int characterHandle, UUID characterId, List<ReservedItem> leaving, List<CommittedItemRow> committedRows) {
        release(leaving);
        final Player player = loaded(characterHandle, characterId);
        if (player == null) {
            log.error("Committed items of {} have no character in memory to apply to", characterId);
            return;
        }
        // Parts of one row (an item and the fee from its stack) leave that row together.
        final Int2LongMap left = new Int2LongLinkedOpenHashMap();
        final Int2ObjectMap<ItemRowState> rows = new Int2ObjectOpenHashMap<>();
        for (ReservedItem item : leaving) {
            left.mergeLong(item.row().itemHandle(), item.count(), Long::sum);
            rows.put(item.row().itemHandle(), item.row());
        }

        final Map<UUID, Long> versions = new HashMap<>();
        final Map<UUID, ItemEntity> written = new HashMap<>();
        final Set<UUID> removed = new HashSet<>();
        for (CommittedItemRow committed : committedRows) {
            final CommittedItem row = (CommittedItem) committed;
            versions.put(row.itemId(), row.version());
            if (characterId.equals(row.ownerId())) {
                written.put(row.itemId(), row.entity());
            } else {
                removed.add(row.itemId());
            }
        }

        final ItemContainer inventory = player.getInventory();
        final List<Item> changed = new ArrayList<>();
        for (Int2LongMap.Entry entry : left.int2LongEntrySet()) {
            final ItemRowState row = rows.get(entry.getIntKey());
            final Item item = inventory.getItemIncludingPending(row.itemHandle());
            if (item == null) {
                log.error("Item {} of a committed move is no longer in {}", row, inventory);
                continue;
            }
            if (entry.getLongValue() < row.count()) {
                take(inventory, item, entry.getLongValue(), changed);
                item.setVersion(versions.get(row.itemId()));
            } else {
                // The row left whole; what the stack took in since the reservation has no row and stays as a new one.
                replace(inventory, item, item.getCount() - entry.getLongValue(), changed);
            }
        }
        committedElsewhere(characterId, written, removed);
        refresh(player, changed, false);
    }

    public void applyIncoming(IncomingTargets targets, List<CommittedItemRow> committedRows) {
        release(targets);
        final Player player = loaded(targets.characterHandle(), targets.characterId());
        if (player == null) {
            log.error("Committed items of {} have no character in memory to apply to", targets.characterId());
            return;
        }
        final Map<UUID, ItemRowState> captured = new HashMap<>();
        targets.stacks().forEach(stack -> captured.put(stack.itemId(), stack));
        if (targets.adena() != null) {
            captured.put(targets.adena().itemId(), targets.adena());
        }

        // A row may come twice, paid from and then merged into: its last state counts, and what it took adds up.
        final Map<UUID, CommittedItem> rows = new LinkedHashMap<>();
        for (CommittedItemRow committed : committedRows) {
            rows.merge(
                    committed.itemId(),
                    (CommittedItem) committed,
                    (first, last) -> last.toBuilder()
                            .arrived(
                                    ((first.arrived() == null) || (last.arrived() == null))
                                            ? null
                                            : (first.arrived() + last.arrived()))
                            .build());
        }

        final List<Item> changed = new ArrayList<>();
        final Map<UUID, ItemEntity> written = new HashMap<>();
        final Set<UUID> removed = new HashSet<>();
        for (CommittedItem row : rows.values()) {
            final OptionalInt handle = registry.findHandle(row.itemId());
            final Held held = handle.isEmpty() ? null : held(player, handle.getAsInt());
            if (held != null) {
                applyToHeld(player, held, row, captured.get(row.itemId()), changed);
            } else if (!row.deleted()) {
                add(player, row, changed);
            }
            if (row.deleted()) {
                removed.add(row.itemId());
            } else {
                written.put(row.itemId(), row.entity());
            }
        }
        committedElsewhere(targets.characterId(), written, removed);
        refresh(player, changed, true);
    }

    /** The character in the world, or loaded into a session but not yet in it; {@code null} when neither. */
    public Player loaded(int characterHandle, UUID characterId) {
        final Player player = World.getPlayer(characterHandle);
        return player != null
                ? player
                : WorldPartition.loadedCharacters().find(characterId).orElse(null);
    }

    private void applyToHeld(Player player, Held held, CommittedItem row, ItemRowState captured, List<Item> changed) {
        final Item item = held.item();
        if (row.deleted()) {
            final long left = captured == null ? 0 : (item.getCount() - captured.count());
            replace(held.container(), item, left, changed(player, held, changed));
            return;
        }
        final long delta;
        if (captured != null) {
            delta = row.count() - captured.count();
        } else if (row.arrived() != null) {
            delta = row.arrived();
        } else {
            // A replay into a stack nobody captured: only the row's state is known, and the row is the truth.
            delta = row.count() - item.getCount();
        }
        if (delta != 0) {
            take(held.container(), item, -delta, changed(player, held, changed));
        }
        item.setVersion(row.version());
    }

    private void add(Player player, CommittedItem row, List<Item> changed) {
        final ItemContainer container = switch (row.location()) {
            case INVENTORY, PAPERDOLL -> player.getInventory();
            case WAREHOUSE -> player.getWarehouse();
            case FREIGHT -> player.getFreight();
            default -> null;
        };
        if (container == null) {
            log.error("Committed row {} lands where {} holds nothing in memory", row, player);
            return;
        }
        final Item item = Item.restoreStored(player.getObjectId(), registry.handleOf(row.itemId()), row.entity());
        if (item == null) {
            return;
        }
        final boolean inventory = container == player.getInventory();
        final Item unsaved = item.isStackable() ? container.getItemByItemIdIncludingPending(item.getId()) : null;
        if ((unsaved != null) && !unsaved.hasRow()) {
            // A mid-flight arrival stays unsaved: the committed row absorbs it, the next save stores the sum.
            item.setCount(item.getCount() + unsaved.getCount());
            container.removeCommitted(unsaved);
            if (inventory) {
                changed.add(unsaved);
            }
        }
        container.addCommitted(item);
        if (inventory) {
            changed.add(item);
        }
    }

    /** Takes {@code count} off a stack whose row stays; a negative count adds. */
    private void take(ItemContainer container, Item item, long count, List<Item> changed) {
        if (!container.changeCommitted(item, -count)) {
            // Broken invariant: the row is already written, so only memory drops the stack.
            log.error(
                    "Memory lost more of item {} than its committed row: {} left, {} to take; dropped from memory only",
                    registry.idOf(item.getObjectId()),
                    item.getCount(),
                    count);
            container.removeCommitted(item);
        }
        changed.add(item);
    }

    private static void replace(ItemContainer container, Item item, long left, List<Item> changed) {
        container.removeCommitted(item);
        changed.add(item);
        if (left > 0) {
            final Item rest = container.addItem(ItemProcessType.TRANSFER, item.getId(), left, null, null);
            if (rest != null) {
                changed.add(rest);
            }
        }
    }

    // Only inventory changes are shown: the warehouse and freight windows list their items when they open.
    private static List<Item> changed(Player player, Held held, List<Item> changed) {
        return held.container() == player.getInventory() ? changed : new ArrayList<>();
    }

    private static Held held(Player player, int handle) {
        for (ItemContainer container : List.of(player.getInventory(), player.getWarehouse(), player.getFreight())) {
            final Item item = container.getItemIncludingPending(handle);
            if (item != null) {
                return new Held(container, item);
            }
        }
        return null;
    }

    // No packets before world entry: entering sends the whole inventory.
    private static void refresh(Player player, List<Item> changed, boolean fullList) {
        if (!changed.isEmpty() && (World.getPlayer(player.getObjectId()) == player)) {
            player.getInventory().sendCommittedChanges(changed, fullList);
        }
    }

    private static UnstoredItem unstoredRow(UUID itemId, UUID ownerId, Item item) {
        return UnstoredItem.builder()
                .columns(ItemColumns.of(itemId, ownerId, item.toRow()))
                .augmentationId(item.isAugmented() ? item.getAugmentation().getAugmentationId() : null)
                .elementals(item.elementalRows())
                .build();
    }

    // The character's next save neither writes these rows again nor touches a row the transaction took.
    private static void committedElsewhere(UUID characterId, Map<UUID, ItemEntity> written, Set<UUID> removed) {
        WorldPartition.writeBehind()
                .find(characterId)
                .ifPresent(aggregate -> ((CharacterAggregate) aggregate).items().committedElsewhere(written, removed));
    }

    private record Held(ItemContainer container, Item item) {}
}
