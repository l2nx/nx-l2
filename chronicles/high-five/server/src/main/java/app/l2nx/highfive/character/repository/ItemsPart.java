/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.MovableRows;
import app.l2nx.engine.core.persistence.aggregate.PartReader;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemRow;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Items of a character, plus those it dropped while they lie on the ground (written without an owner). A pending item
 * belongs to the value transaction until its outcome; the live item takes its version back from every commit.
 */
public final class ItemsPart implements MovableRows<UUID, ItemEntity> {
    public static final String TABLE = "items";

    private static final Items NOTHING = new Items(List.of(), Map.of());

    private final UUID characterId;
    private final Supplier<Collection<Item>> owned;
    private final ItemHolding holding;
    private final IdentityRegistry registry;
    // From the last diff to its commit, which hands the saved versions back to these items: they stand in the order of
    // the snapshot. Kept longer, both would take an eighth of the memory of an item.
    private List<Item> diffed = List.of();
    private Items taken = NOTHING;
    // What each of the character's items stores, as the last save saw it.
    private List<ItemRow> lastSeen = List.of();

    /** @param owned the items of the character's containers, pending ones included */
    public ItemsPart(
            UUID characterId, Supplier<Collection<Item>> owned, ItemHolding holding, IdentityRegistry registry) {
        this.characterId = characterId;
        this.owned = owned;
        this.holding = holding;
        this.registry = registry;
    }

    public AggregatePart<UUID, ItemEntity> part(
            Collection<ItemEntity> loaded, PartWriter<ItemEntity> writer, PartReader<UUID, ItemEntity> reader) {
        final Map<UUID, ItemEntity> rows = new HashMap<>();
        loaded.forEach(item -> rows.put(item.id(), item));
        return new AggregatePart<>(TABLE, rows, this::take, writer, reader, this, this::state);
    }

    @Override
    public Set<UUID> destroyed() {
        return holding.destroyed();
    }

    /** The live version: a save of the item's last holder may have committed it after the destroy. */
    @Override
    public ItemEntity storedRow(UUID destroyed) {
        final Item item = holding.destroyedItem(destroyed);
        return item.getVersion() == 0 ? null : item.toEntity(destroyed, null);
    }

    @Override
    public boolean isGone(ItemEntity memory) {
        return memory.count() <= 0;
    }

    @Override
    public List<ItemEntity> bases(ItemEntity memory, ItemEntity stored) {
        return memory.bases(stored);
    }

    @Override
    public ItemEntity rebase(ItemEntity memory, ItemEntity stored) {
        return memory.toBuilder().version(stored == null ? 0 : stored.version()).build();
    }

    @Override
    public void committed(Map<UUID, ItemEntity> stored, Set<UUID> deleted) {
        stored.forEach((itemId, row) -> {
            final Integer place = taken.places().get(itemId);
            if (place != null) {
                diffed.get(place).setVersion(row.version());
            }
        });
        diffed = List.of();
        taken = NOTHING;
        // A deleted row may belong to an item still alive, one sold to a merchant that is bought back.
        for (UUID itemId : deleted) {
            registry.findHandle(itemId).ifPresent(handle -> {
                final Item alive = LiveItems.find(handle);
                if (alive != null) {
                    alive.setVersion(0);
                }
            });
        }
    }

    /** The same list as long as the character holds the same items and nothing stored of them changes. */
    private List<ItemRow> state() {
        final List<ItemRow> now = new ArrayList<>(lastSeen.size());
        owned.get().forEach(item -> now.add(item.row()));
        holding.onGround().forEach(item -> now.add(item.row()));
        // An item that came and was destroyed since the last save is in neither list, but its row has to go.
        if (!holding.destroyed().isEmpty() || !sameInstances(now, lastSeen)) {
            lastSeen = now;
        }
        return lastSeen;
    }

    private static boolean sameInstances(List<ItemRow> now, List<ItemRow> before) {
        if (now.size() != before.size()) {
            return false;
        }
        for (int i = 0; i < now.size(); i++) {
            if (now.get(i) != before.get(i)) {
                return false;
            }
        }
        return true;
    }

    Snapshot<UUID, ItemEntity> take() {
        final List<Item> items = new ArrayList<>(lastSeen.size());
        final List<Held> held = new ArrayList<>(lastSeen.size());
        // Reserved ones too: the save before their value transaction needs them, and none runs during it.
        for (Item item : owned.get()) {
            items.add(item);
            held.add(held(item, characterId));
        }
        for (Item item : holding.onGround()) {
            items.add(item);
            held.add(held(item, null));
        }
        diffed = items;
        taken = new Items(held, new HashMap<>());
        return taken;
    }

    private static Held held(Item item, UUID ownerId) {
        return Held.builder()
                .itemId(item.getPersistentId())
                .ownerId(ownerId)
                .row(item.row())
                .version(item.getVersion())
                .build();
    }

    /** One item at the moment of the snapshot. */
    @Builder
    private record Held(UUID itemId, UUID ownerId, ItemRow row, long version) {
        private ItemEntity entity(ItemEntity saved) {
            return (saved != null) && row.isStoredAs(saved, itemId, ownerId, version)
                    ? saved
                    : row.toEntity(itemId, ownerId, version);
        }
    }

    /**
     * @param places of the items in the list by id, so that the loop does not look through all of them. The one thing in a
     *     snapshot that changes: the writer fills it with the rows, and the loop reads it when it takes the answer. The
     *     inbox of the loop, through which the answer comes, puts the two in order
     */
    private record Items(List<Held> held, Map<UUID, Integer> places) implements Snapshot<UUID, ItemEntity> {
        @Override
        public Set<UUID> keys() {
            return held.stream().map(Held::itemId).collect(Collectors.toSet());
        }

        @Override
        public Map<UUID, ItemEntity> rows(Function<UUID, ItemEntity> saved) {
            final Map<UUID, ItemEntity> rows = new HashMap<>();
            for (int place = 0; place < held.size(); place++) {
                final Held item = held.get(place);
                rows.put(item.itemId(), item.entity(saved.apply(item.itemId())));
                places.put(item.itemId(), place);
            }
            return rows;
        }
    }
}
