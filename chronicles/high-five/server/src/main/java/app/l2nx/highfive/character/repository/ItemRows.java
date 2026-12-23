/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.persistence.aggregate.StoredTable;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** The items of all characters: one that has changed hands may still be another's in the database. */
public record ItemRows(ItemRepository items) implements StoredTable<UUID, ItemEntity> {
    @Override
    public Collection<ItemEntity> read(Set<UUID> holders, Set<UUID> held) {
        return items.findHeld(holders, held);
    }

    @Override
    public UUID holderOf(ItemEntity row) {
        return row.ownerId();
    }

    @Override
    public UUID keyOf(ItemEntity row) {
        return row.id();
    }
}
