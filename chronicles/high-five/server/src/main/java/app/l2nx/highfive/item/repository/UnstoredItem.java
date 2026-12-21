/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.repository;

import app.l2nx.engine.core.persistence.value.item.UnstoredRow;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/**
 * An item memory created since its last save, as the legacy save would store it; a value transaction inserts it first.
 */
@Builder(toBuilder = true)
public record UnstoredItem(ItemColumns columns, Integer augmentationId, List<ItemElemental> elementals)
        implements UnstoredRow {
    public UnstoredItem {
        elementals = List.copyOf(elementals);
    }

    public UUID itemId() {
        return columns.id();
    }
}
